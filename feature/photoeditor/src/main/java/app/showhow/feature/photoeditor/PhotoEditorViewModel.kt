package app.showhow.feature.photoeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import androidx.core.content.res.ResourcesCompat
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.GuideRepository
import app.showhow.designsystem.R
import app.showhow.render.EditModel
import app.showhow.render.PhotoRenderer
import app.showhow.render.resolveErasures
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class PhotoEditorViewModel @Inject constructor(
    private val guides: GuideRepository,
    @ApplicationContext private val context: Context,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val draftId = savedState.get<String>("photoEditDraftId") ?: UUID.randomUUID().toString().also {
        savedState["photoEditDraftId"] = it
    }
    private val draft = PhotoEditDraft({ File(context.noBackupFilesDir, "photo-edit-drafts") }, draftId)
    private var draftJob: Job? = null
    private var typeface: android.graphics.Typeface? = null
    internal var renderer = PhotoRenderer()
        private set
    internal var session by mutableStateOf<EditSession?>(null)
        private set
    internal var bitmap by mutableStateOf<Bitmap?>(null)
        private set
    internal var opening by mutableStateOf(false)
        private set
    internal var saving by mutableStateOf(false)
        private set
    internal var error by mutableStateOf<String?>(null)
        private set
    internal var done by mutableStateOf(false)
        private set
    internal var pendingApply by mutableStateOf(false)
        private set
    private var revision = 0
    private var pendingModel: EditModel? = null

    internal fun open(id: String, accent: Int) {
        if (opening || session != null) return
        opening = true
        error = null
        viewModelScope.launch {
            try {
                val source = guides.photoEditSource(id) ?: throw IOException("Photo missing")
                val (image, edit) = withContext(Dispatchers.IO) {
                    val model = source.editJson?.let(EditModel::fromJson) ?: EditModel()
                    typeface = ResourcesCompat.getFont(context, R.font.onest_semibold)
                    val photo = BitmapFactory.decodeFile(source.original.path) ?: throw IOException("Cannot decode photo")
                    photo to model
                }
                revision = source.revision
                renderer = PhotoRenderer(typeface)
                bitmap = image
                val editor = EditSession(withContext(Dispatchers.Default) {
                    edit.resolveErasures(image.width, image.height)
                }, accent)
                if (!source.pending) {
                    draft.read(source.revision)?.let { recovered ->
                        editor.commit(withContext(Dispatchers.Default) {
                            recovered.resolveErasures(image.width, image.height)
                        })
                    }
                    startDraftWrites(editor, source.revision)
                }
                session = editor
                if (source.pending) {
                    try {
                        guides.finishPhotoEdit(id, revision) { original, target -> PhotoRenderer(typeface).renderToFile(original, edit, target) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        pendingModel = edit
                        pendingApply = true
                        error = "Не удалось обновить превью. Проверьте, хватает ли места на телефоне."
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Не удалось открыть фото."
            } finally {
                opening = false
            }
        }
    }

    internal fun apply(id: String) {
        val session = session ?: return
        if (saving || opening) return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                val edit = session.model
                val json = withContext(Dispatchers.Default) { edit.takeUnless { it == EditModel() }?.toJson() }
                if (session.dirty && !pendingApply) {
                    val photo = bitmap ?: throw IOException("Photo missing")
                    revision = guides.commitPhotoEdit(id, revision, json) { target ->
                        PhotoRenderer(typeface).saveLastFrame(photo, edit, target)
                    }
                    pendingApply = json != null
                    pendingModel = edit.takeIf { pendingApply }
                    clearDraft()
                }
                if (pendingApply) {
                    val committed = pendingModel ?: edit
                    guides.finishPhotoEdit(id, revision) { original, target ->
                        PhotoRenderer(typeface).renderToFile(original, committed, target)
                    }
                    pendingApply = false
                    pendingModel = null
                }
                clearDraft()
                done = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = if (pendingApply) "Не удалось обновить превью. Проверьте, хватает ли места на телефоне."
                    else "Не удалось сохранить правки. Проверьте, хватает ли места на телефоне."
            } finally {
                saving = false
            }
        }
    }

    internal fun clearError() {
        error = null
    }

    internal fun leave() {
        if (saving || done) return
        viewModelScope.launch {
            clearDraft()
            done = true
        }
    }

    private fun startDraftWrites(editor: EditSession, revision: Int) {
        draftJob = viewModelScope.launch {
            snapshotFlow { editor.model }.collect { model ->
                try {
                    if (model == editor.initial) draft.clear() else draft.write(revision, model)
                } catch (_: IOException) {
                    error = "Не удалось сохранить черновик правок. Проверьте, хватает ли места на телефоне."
                }
            }
        }
    }

    private suspend fun clearDraft() {
        draftJob?.cancelAndJoin()
        draftJob = null
        draft.clear()
    }
}
