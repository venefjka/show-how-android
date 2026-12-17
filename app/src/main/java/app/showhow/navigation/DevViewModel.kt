package app.showhow.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.FolderResult
import app.showhow.data.repo.GuideRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Helpers for the foundation-phase stubs and debug tools; goes away with the stubs. */
@HiltViewModel
class DevViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val guides: GuideRepository,
    private val folders: FolderRepository,
    private val db: ShowHowDatabase,
) : ViewModel() {

    private var leaveGuide: String? = null

    /** Leaving the S06 stub drops a guide nobody filled (what S06 will do on exit). */
    fun discardOnLeave(guideId: String) { leaveGuide = guideId }

    override fun onCleared() {
        val id = leaveGuide ?: return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { guides.discardGuideIfEmpty(id) }
    }

    /** Debug: the sample library of Figma «S02 / Default». Photos come from debug assets only. */
    fun seedSamples(onDone: () -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        suspend fun folder(name: String) = (folders.create(name) as? FolderResult.Ok)?.id
        val home = folder("Дом"); val pc = folder("Компьютер")
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        data class S(val title: String, val folder: String?, val photo: String?, val ready: Boolean, val ageMs: Long)
        val samples = listOf(
            S("Сборка компьютера", pc, "pc-01", false, 2 * 3_600_000L),
            S("", null, "untitled-01", false, day + 3_600_000L),
            S("Очистка кофемашины", home, "coffee-01", true, 11 * day),
            S("Настройка роутера", home, null, true, 18 * day),
            S("Замена батарейки в пульте", null, "battery-01", true, 25 * day),
            S("Промыть поддон кофемашины", home, "coffee-03-tray", true, 27 * day),
            S("Установка оперативной памяти", pc, "pc-ram", true, 29 * day),
            S("Смена пароля Wi-Fi", home, "router-01", false, 31 * day),
            S("Чистка корпуса компьютера", pc, "pc-01", true, 33 * day),
        )
        for (s in samples) {
            val id = guides.createGuide(s.folder)
            guides.updateMeta(id, s.title, "")
            val step = guides.addStep(id)
            guides.updateBlockText(step, "Первый шаг", "")
            s.photo?.let { p -> runCatching { guides.addPhoto(step) { context.assets.open("samples/$p.jpg") } } }
            if (s.ready) guides.complete(id)
            // A draft of a guide that was ready before: «Отменить правки» shows in its card menu.
            if (s.title == "Смена пароля Wi-Fi") { guides.complete(id); guides.updateBlockText(step, "Первый шаг, правка", "") }
            db.openHelper.writableDatabase.execSQL("UPDATE guide SET updatedAt = ? WHERE id = ?", arrayOf<Any>(now - s.ageMs, id))
        }
        launch(Dispatchers.Main) { onDone() }
    }
}
