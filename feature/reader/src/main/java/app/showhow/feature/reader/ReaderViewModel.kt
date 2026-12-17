package app.showhow.feature.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.PreferencesRepository
import app.showhow.model.Guide
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class ReaderGuide(val guide: Guide?, val folderName: String?)
private data class ReadingPosition(val stepId: String?)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    guides: GuideRepository,
    folders: FolderRepository,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    private val guideId: String = checkNotNull(saved["guideId"])
    private val writes = Mutex()
    private val sessionPosition = MutableStateFlow<ReadingPosition?>(null)
    internal val positionNotice = MutableStateFlow<String?>(null)
    internal val data = combine(guides.observeGuide(guideId), folders.observeFolders()) { guide, allFolders ->
        ReaderGuide(guide, allFolders.firstOrNull { it.id == guide?.folderId }?.name)
    }.catch { emit(ReaderGuide(null, null)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    internal val lastStep = combine(preferences.lastStep(guideId).catch { emit(null) }, sessionPosition) { stored, session ->
        if (session == null) stored else session.stepId
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    internal val currentStep = saved.getStateFlow<String?>("readerStepId", null)

    fun openStep(id: String) {
        saved["readerStepId"] = id
        savePosition(id)
    }

    fun showContents() { saved.set<String?>("readerStepId", null) }

    fun finishReading() {
        showContents()
        savePosition(null)
    }

    private fun savePosition(stepId: String?) {
        sessionPosition.value = ReadingPosition(stepId)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                writes.withLock {
                    try {
                        if (stepId == null) preferences.clearLastStep(guideId)
                        else preferences.setLastStep(guideId, stepId)
                    } catch (_: IOException) {
                        positionNotice.value = "Не удалось сохранить позицию чтения."
                    }
                }
            }
        }
    }
}
