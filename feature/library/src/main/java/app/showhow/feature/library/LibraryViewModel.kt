package app.showhow.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.FolderResult
import app.showhow.data.repo.GuideRepository
import app.showhow.model.Folder
import app.showhow.model.FolderNameProblem
import app.showhow.model.GuideSummary
import app.showhow.model.LibraryFilter
import app.showhow.model.LibrarySort
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A folder in the chooser: its cover is the newest guide's cover, as in the prototype (null: no photo there). */
data class FolderItem(val folder: Folder, val coverPath: String?)

/** What sits over the library: one at a time, each closes on Back or a scrim tap. */
enum class Overlay { NONE, CHOOSER, NEW_FOLDER, RENAME_FOLDER, DELETE_FOLDER, GUIDE_MENU, MOVE_GUIDE, DELETE_GUIDE, REVERT_GUIDE, MOVE_SELECTION, DELETE_SELECTION }

data class LibraryState(
    val loading: Boolean = true,
    /** Storage could not be read. */
    val failed: Boolean = false,
    /** Nothing at all in the current view (whole library, or the open folder). */
    val isEmpty: Boolean = false,
    val items: List<GuideSummary> = emptyList(),
    val sort: LibrarySort = LibrarySort.RECENT,
    val searching: Boolean = false,
    val query: String = "",
    val folders: List<FolderItem> = emptyList(),
    /** The open folder (S03); null is all instructions. */
    val folder: Folder? = null,
    val overlay: Overlay = Overlay.NONE,
    /** Text of the folder name field while naming. */
    val nameDraft: String = "",
    val nameProblem: FolderNameProblem? = null,
    /** The guide whose card menu or confirmation is open. */
    val menuGuide: GuideSummary? = null,
    /** Selection mode: the capsule gives way to the selection bar. */
    val selecting: Boolean = false,
    /** Checked guides that still exist. */
    val selected: Set<String> = emptySet(),
)

private data class Ui(
    val sort: String, val query: String, val searching: Boolean, val folderId: String?,
    val overlay: Overlay, val draft: String, val problem: FolderNameProblem?, val menuId: String?,
    val selection: List<String>?,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val guides: GuideRepository,
    private val folderRepo: FolderRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    // Everything the person set survives leaving to a guide and process death.
    private val sort = saved.getStateFlow(KEY_SORT, LibrarySort.RECENT.name)
    private val query = saved.getStateFlow(KEY_QUERY, "")
    private val searching = saved.getStateFlow(KEY_SEARCHING, false)
    private val folderId = saved.getStateFlow<String?>(KEY_FOLDER, null)
    private val overlay = saved.getStateFlow(KEY_OVERLAY, Overlay.NONE.name)
    private val draft = saved.getStateFlow(KEY_DRAFT, "")
    private val problem = MutableStateFlow<FolderNameProblem?>(null)
    private val menuId = saved.getStateFlow<String?>(KEY_MENU, null)
    private val selection = saved.getStateFlow<ArrayList<String>?>(KEY_SELECTION, null)
    private val reload = MutableStateFlow(0)

    private val library = reload.flatMapLatest {
        combine(guides.observeLibrary(), folderRepo.observeFolders()) { g, f -> Result.success(g to f) }
            .catch { emit(Result.failure(it)) }
    }

    private val ui = combine(
        combine(sort, query, searching, folderId) { s, q, on, f -> listOf<Any?>(s, q, on, f) },
        combine(overlay, draft, problem, menuId) { o, d, p, m -> listOf<Any?>(o, d, p, m) },
        selection,
    ) { a, b, sel ->
        Ui(a[0] as String, a[1] as String, a[2] as Boolean, a[3] as String?,
            Overlay.valueOf(b[0] as String), b[1] as String, b[2] as FolderNameProblem?, b[3] as String?, sel)
    }

    val state: StateFlow<LibraryState> = combine(library, ui) { lib, u ->
        val sortValue = LibrarySort.valueOf(u.sort)
        val (all, folders) = lib.getOrNull() ?: (null to emptyList())
        // A folder deleted meanwhile (or never there after a restore) falls back to all instructions.
        val folder = folders.firstOrNull { it.id == u.folderId }
        val menuGuide = all?.firstOrNull { it.id == u.menuId }
        // A guide that vanished meanwhile closes its menu or confirmation.
        val guideOverlay = u.overlay in GUIDE_OVERLAYS
        val overlayNow = if (guideOverlay && menuGuide == null) Overlay.NONE else u.overlay
        val inView = all?.filter { folder == null || it.folderId == folder.id }
        LibraryState(
            loading = false,
            failed = lib.isFailure,
            isEmpty = inView?.isEmpty() == true,
            items = inView?.let { LibraryFilter.apply(it, query = if (u.searching && folder == null) u.query else "", sort = sortValue) }.orEmpty(),
            sort = sortValue,
            searching = u.searching && folder == null,
            query = u.query,
            folders = folders.map { f ->
                FolderItem(f, all.orEmpty().filter { it.folderId == f.id }.maxByOrNull { it.updatedAt }?.coverPath)
            },
            folder = folder,
            overlay = overlayNow,
            nameDraft = u.draft,
            nameProblem = u.problem,
            menuGuide = menuGuide,
            selecting = u.selection != null,
            selected = u.selection.orEmpty().filter { id -> all?.any { it.id == id } == true }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun toggleSort() {
        saved[KEY_SORT] = if (sort.value == LibrarySort.RECENT.name) LibrarySort.TITLE.name else LibrarySort.RECENT.name
    }

    fun openSearch() { saved[KEY_SEARCHING] = true }
    fun setQuery(q: String) { saved[KEY_QUERY] = q }
    /** The one reset action: clears the query and leaves search. */
    fun closeSearch() { saved[KEY_QUERY] = ""; saved[KEY_SEARCHING] = false }
    fun retry() { reload.value++ }

    /* ---- folders ---- */

    fun openChooser() = setOverlay(Overlay.CHOOSER)
    fun closeOverlay() { setOverlay(Overlay.NONE); problem.value = null }

    /** Choosing a folder goes straight to its view. */
    fun openFolder(id: String) { saved[KEY_FOLDER] = id; closeSearch(); closeOverlay() }
    fun showAll() { saved[KEY_FOLDER] = null; closeOverlay() }

    fun startNewFolder() { saved[KEY_DRAFT] = ""; problem.value = null; setOverlay(Overlay.NEW_FOLDER) }
    fun startRename() { saved[KEY_DRAFT] = state.value.folder?.name.orEmpty(); problem.value = null; setOverlay(Overlay.RENAME_FOLDER) }
    fun setDraft(text: String) { saved[KEY_DRAFT] = text.take(MAX_NAME); problem.value = null }

    /** ✓ on the keyboard: creating opens the new folder, renaming stays in it. Invalid names keep the field open. */
    fun saveName() = viewModelScope.launch {
        val name = draft.value.trim()
        val result = when (Overlay.valueOf(overlay.value)) {
            Overlay.NEW_FOLDER -> failSafe(FAIL_SAVE_FOLDER) { folderRepo.create(name) }
            Overlay.RENAME_FOLDER -> folderId.value?.let { id -> failSafe(FAIL_SAVE_FOLDER) { folderRepo.rename(id, name) } }
            else -> null
        } ?: return@launch // a failed write keeps the field open with the typed name
        when (result) {
            is FolderResult.Invalid -> problem.value = result.problem
            is FolderResult.Ok -> if (Overlay.valueOf(overlay.value) == Overlay.NEW_FOLDER) openFolder(result.id) else closeOverlay()
        }
    }

    /** Trash in the folder header: an empty folder goes at once, a folder with guides asks first. */
    fun requestDeleteFolder() {
        val f = state.value.folder ?: return
        if (f.guideCount == 0) deleteFolder() else setOverlay(Overlay.DELETE_FOLDER)
    }

    /** Guides stay in the library without a folder (FK SET NULL); the view returns to all instructions. */
    fun deleteFolder() {
        val id = folderId.value ?: return
        showAll()
        write(FAIL_DELETE_FOLDER) { folderRepo.delete(id) }
    }

    /** Back: closes what is on top first, then search, then the folder view. Returns false when nothing was open. */
    fun back(): Boolean = when {
        overlay.value == Overlay.MOVE_GUIDE.name -> { menuBack(); true }
        overlay.value != Overlay.NONE.name -> { closeOverlay(); true }
        selection.value != null -> { endSelection(); true }
        searching.value -> { closeSearch(); true }
        folderId.value != null -> { showAll(); true }
        else -> false
    }

    /* ---- card menu (long press or ⋮) ---- */

    fun openMenu(guideId: String) { saved[KEY_MENU] = guideId; setOverlay(Overlay.GUIDE_MENU) }
    fun showMoveChoices() = setOverlay(Overlay.MOVE_GUIDE)
    /** Back inside the menu returns from the folder choices to the actions. */
    fun menuBack() = setOverlay(Overlay.GUIDE_MENU)

    /** Moving never turns a ready guide into a draft (decided 2026-12-09). */
    fun moveTo(folderId: String?) {
        val id = menuId.value ?: return
        closeOverlay()
        write(FAIL_MOVE) { guides.setFolder(id, folderId) }
    }

    fun duplicate() {
        val id = menuId.value ?: return
        closeOverlay()
        write(FAIL_COPY) { _reveal.value = guides.duplicate(id, untitledLabel = UNTITLED) }
    }

    /** A new copy the list scrolls to once it shows up (as in the prototype). */
    private val _reveal = MutableStateFlow<String?>(null)
    val reveal: StateFlow<String?> = _reveal
    fun revealed() { _reveal.value = null }

    /* ---- selection ---- */

    /** «Выбрать» in the card menu: selection starts with that card checked. */
    fun startSelection() {
        val id = menuId.value ?: return
        closeOverlay()
        saved[KEY_SELECTION] = arrayListOf(id)
    }
    fun toggleSelected(id: String) {
        val now = selection.value ?: return
        saved[KEY_SELECTION] = ArrayList(if (id in now) now - id else now + id)
    }
    fun endSelection() { closeOverlay(); saved[KEY_SELECTION] = null }
    fun requestMoveSelection() = setOverlay(Overlay.MOVE_SELECTION)
    fun requestDeleteSelection() = setOverlay(Overlay.DELETE_SELECTION)

    /** Moves every checked guide and ends the selection (prototype); ready guides stay ready. */
    fun moveSelection(folderId: String?) {
        val ids = state.value.selected
        endSelection()
        write(FAIL_MOVE) { guides.setFolder(ids, folderId) }
    }

    /** «Отмена» in the confirmation keeps the selection; «Удалить» removes the cards at once, no Undo. */
    fun deleteSelection() {
        val ids = state.value.selected
        endSelection()
        write(FAIL_DELETE) { guides.deleteGuides(ids) }
    }

    fun requestDeleteGuide() = setOverlay(Overlay.DELETE_GUIDE)
    fun requestRevert() = setOverlay(Overlay.REVERT_GUIDE)

    /** No Undo: the card leaves the list at once. */
    fun deleteGuide() {
        val id = menuId.value ?: return
        closeOverlay()
        write(FAIL_DELETE) { guides.deleteGuide(id) }
    }

    /** «Отменить правки»: the last completed version, ready again, in its current folder. */
    fun revertGuide() {
        val id = menuId.value ?: return
        closeOverlay()
        write(FAIL_REVERT) { guides.revertToRestorePoint(id) }
    }

    /* ---- create ---- */

    private var creating = false

    /** «Создать» / «+» in a folder: a new untitled draft in the open folder; the caller opens S06.
     *  A second tap while the first is still creating does nothing (no duplicate drafts). */
    fun create(onCreated: (guideId: String) -> Unit) {
        if (creating) return
        creating = true
        val folder = state.value.folder?.id
        viewModelScope.launch {
            try {
                failSafe(FAIL_CREATE) { guides.createGuide(folderId = folder) }?.let(onCreated)
            } finally { creating = false }
        }
    }

    private fun setOverlay(o: Overlay) { saved[KEY_OVERLAY] = o.name }

    /* ---- write failures ---- */

    /**
     * A write that could not be stored (full storage, damaged database) shows a short notice above the
     * capsule instead of closing the app. Transactions keep the data as it was before the action.
     */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice
    fun dismissNotice() { _notice.value = null }

    private fun write(failText: String, block: suspend () -> Unit) {
        viewModelScope.launch { failSafe(failText, block) }
    }

    private suspend fun <T> failSafe(failText: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("Library", failText, e)
        _notice.value = failText
        null
    }

    companion object {
        const val MAX_NAME = 40
        const val UNTITLED = "Без названия"
        // Working copy, not in the sources yet: «Не удалось …» plus the likely cause, nothing technical.
        private const val SPACE = "Проверьте, хватает ли места на телефоне."
        const val FAIL_MOVE = "Не удалось переместить. $SPACE"
        const val FAIL_COPY = "Не удалось создать копию. $SPACE"
        const val FAIL_DELETE = "Не удалось удалить. Попробуйте ещё раз."
        const val FAIL_REVERT = "Не удалось вернуть готовую версию. $SPACE"
        const val FAIL_CREATE = "Не удалось создать инструкцию. $SPACE"
        const val FAIL_SAVE_FOLDER = "Не удалось сохранить папку. $SPACE"
        const val FAIL_DELETE_FOLDER = "Не удалось удалить папку. Попробуйте ещё раз."
        private val GUIDE_OVERLAYS = setOf(Overlay.GUIDE_MENU, Overlay.MOVE_GUIDE, Overlay.DELETE_GUIDE, Overlay.REVERT_GUIDE)
        private const val KEY_MENU = "menuGuide"
        private const val KEY_SELECTION = "selection"
        private const val KEY_SORT = "sort"
        private const val KEY_QUERY = "query"
        private const val KEY_SEARCHING = "searching"
        private const val KEY_FOLDER = "folder"
        private const val KEY_OVERLAY = "overlay"
        private const val KEY_DRAFT = "nameDraft"
    }
}
