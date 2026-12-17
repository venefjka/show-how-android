package app.showhow.feature.pdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.files.TemporaryFiles
import app.showhow.data.repo.GuideRepository
import app.showhow.designsystem.R
import app.showhow.render.EditModel
import app.showhow.render.PdfPhotoException
import app.showhow.render.PhotoRenderer
import app.showhow.render.pdfFileName
import app.showhow.render.writeGuidePdf
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PDF_TYPE = "application/pdf"
private const val SAVE_SOURCE = "pdfSaveSource"

internal data class PdfExport(val file: File, val pages: Int)

internal data class PdfPreviewState(
    val name: String = "",
    val export: PdfExport? = null,
    val failure: String? = null,
    val saving: Boolean = false,
    val sharing: Boolean = false,
    val previewed: Boolean = false,
    val notice: String? = null,
)

@HiltViewModel
class PdfPreviewViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val guides: GuideRepository,
    private val temporaryFiles: TemporaryFiles,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(PdfPreviewState(saving = savedState.get<String>(SAVE_SOURCE) != null))
    internal val state = mutableState.asStateFlow()
    private var guideId: String? = null
    private var generation: Job? = null

    internal fun open(id: String) {
        if (guideId == id) return
        guideId = id
        generate(id)
    }

    internal fun cancelGeneration() {
        generation?.cancel()
    }

    internal fun close() {
        cancelGeneration()
        val file = mutableState.value.export?.file
        if (file != null && file.path != savedState.get<String>(SAVE_SOURCE)) {
            viewModelScope.launch { temporaryFiles.releasePdf(file) }
        }
        guideId = null
        mutableState.value = PdfPreviewState()
    }

    internal fun retry() {
        if (generation?.isActive == true || mutableState.value.saving || mutableState.value.sharing) return
        guideId?.let(::generate)
    }

    private fun generate(id: String) {
        generation?.cancel()
        val old = mutableState.value
        mutableState.value = PdfPreviewState(name = old.name, saving = old.saving)
        generation = viewModelScope.launch {
            var file: File? = null
            var published = false
            try {
                withContext(Dispatchers.IO) {
                    for (edit in guides.pendingPhotoEdits(id)) {
                        val model = EditModel.fromJson(edit.editJson)
                        val font = ResourcesCompat.getFont(context, R.font.onest_semibold)
                        guides.finishPhotoEdit(edit.id, edit.revision) { original, target ->
                            PhotoRenderer(font).renderToFile(original, model, target)
                        }
                    }
                }
                val snapshot = guides.guideForExport(id)
                if (snapshot == null) {
                    mutableState.value = mutableState.value.copy(failure = "Инструкция недоступна.")
                    return@launch
                }
                val name = pdfFileName(snapshot.title)
                mutableState.value = mutableState.value.copy(name = name)
                val target = temporaryFiles.newPdf(name)
                file = target
                val pages = withContext(Dispatchers.IO) {
                    temporaryFiles.preparePdf(target)
                    writeGuidePdf(
                        snapshot, target,
                        checkNotNull(ResourcesCompat.getFont(context, R.font.onest_regular)),
                        checkNotNull(ResourcesCompat.getFont(context, R.font.onest_bold)),
                        checkNotNull(ResourcesCompat.getFont(context, R.font.onest_medium)),
                        checkNotNull(ResourcesCompat.getFont(context, R.font.onest_semibold)),
                    )
                }
                mutableState.value = mutableState.value.copy(export = PdfExport(target, pages))
                published = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: PdfPhotoException) {
                mutableState.value = mutableState.value.copy(
                    failure = "Не удалось открыть фото. Проверьте фото в инструкции и повторите попытку.",
                )
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(
                    failure = "Не удалось собрать PDF. Проверьте свободное место и повторите попытку.",
                )
            } finally {
                if (!published) withContext(NonCancellable) { file?.let { temporaryFiles.releasePdf(it) } }
            }
        }
        val previous = old.export?.file
        if (previous != null && previous.path != savedState.get<String>(SAVE_SOURCE)) {
            viewModelScope.launch { temporaryFiles.releasePdf(previous) }
        }
    }

    internal fun beginSave(launch: (String) -> Unit) {
        val file = exportForAction()?.file ?: return
        mutableState.value = mutableState.value.copy(saving = true, notice = null)
        viewModelScope.launch {
            try {
                temporaryFiles.protectPdf(file, TemporaryFiles.PdfUse.SAVE)
                savedState[SAVE_SOURCE] = file.path
                launch(file.name)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                temporaryFiles.releaseProtection(file, TemporaryFiles.PdfUse.SAVE)
                savedState.remove<String>(SAVE_SOURCE)
                mutableState.value = mutableState.value.copy(saving = false, notice = "Не удалось открыть окно сохранения.")
            }
        }
    }

    internal fun saveResult(uri: Uri?) {
        val source = savedState.get<String>(SAVE_SOURCE)?.let(::File) ?: return
        viewModelScope.launch {
            val notice = withContext(Dispatchers.IO + NonCancellable) {
                try {
                    if (uri == null) null else {
                        // Open the source first. A reclaimed cache entry must not truncate the destination.
                        source.inputStream().use { input ->
                            val output = context.contentResolver.openOutputStream(uri, "wt")
                                ?: throw IOException("Cannot open PDF destination")
                            output.use { input.copyTo(it) }
                        }
                        "PDF сохранён"
                    }
                } catch (_: Exception) {
                    if (uri != null) {
                        // CreateDocument allocates a new file, so a failed copy can discard it.
                        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    }
                    "Не удалось сохранить PDF. Проверьте свободное место и повторите попытку."
                } finally {
                    temporaryFiles.releaseProtection(source, TemporaryFiles.PdfUse.SAVE)
                    if (mutableState.value.export?.file != source) temporaryFiles.releasePdf(source)
                }
            }
            savedState.remove<String>(SAVE_SOURCE)
            mutableState.value = mutableState.value.copy(saving = false, notice = notice)
        }
    }

    internal fun share(launch: (Intent) -> Unit) {
        val file = exportForAction()?.file ?: return
        mutableState.value = mutableState.value.copy(sharing = true, notice = null)
        viewModelScope.launch {
            var protectedHere = false
            try {
                // The recipient may open the URI after the sheet closes or the process restarts.
                protectedHere = temporaryFiles.protectPdf(file, TemporaryFiles.PdfUse.SHARE)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.pdf", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = PDF_TYPE
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(file.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                launch(Intent.createChooser(send, null))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (protectedHere) temporaryFiles.releaseProtection(file, TemporaryFiles.PdfUse.SHARE)
                mutableState.value = mutableState.value.copy(notice = "Не удалось открыть меню отправки.")
            } finally {
                mutableState.value = mutableState.value.copy(sharing = false)
            }
        }
    }

    internal fun previewFailed(export: PdfExport) {
        val current = mutableState.value
        if (current.export != export || current.failure != null) return
        mutableState.value = current.copy(failure = "Не удалось открыть предпросмотр PDF.")
    }

    internal fun pageRendered(export: PdfExport) {
        val current = mutableState.value
        if (current.export == export && !current.previewed) mutableState.value = current.copy(previewed = true)
    }

    private fun exportForAction() = mutableState.value.let { current ->
        current.export?.takeIf { current.previewed && current.failure == null && !current.saving && !current.sharing }
    }
}
