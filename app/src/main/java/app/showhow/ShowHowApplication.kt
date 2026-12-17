package app.showhow

import android.app.Application
import androidx.core.content.res.ResourcesCompat
import app.showhow.data.files.TemporaryFiles
import app.showhow.data.repo.FileSweeper
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.PreferencesRepository
import app.showhow.designsystem.R
import app.showhow.render.EditModel
import app.showhow.render.PhotoRenderer
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ShowHowApplication : Application() {
    @Inject lateinit var sweeper: FileSweeper
    @Inject lateinit var guides: GuideRepository
    @Inject lateinit var prefs: PreferencesRepository
    @Inject lateinit var temporaryFiles: TemporaryFiles

    /** App-lifetime work that must not be cancelled with a screen. */
    val appScope = CoroutineScope(SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            try {
                temporaryFiles.sweepSharedPdfs()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Retry cache cleanup on the next launch.
            }
        }
        // Clears files left by a crash between a commit and a file delete.
        val started = System.currentTimeMillis()
        appScope.launch {
            sweeper.sweepOrphans(olderThan = started)
            prefs.keepLastStepsOf(guides.allGuideIds())
            for (edit in guides.pendingPhotoEdits()) {
                try {
                    val model = EditModel.fromJson(edit.editJson)
                    val font = ResourcesCompat.getFont(this@ShowHowApplication, R.font.onest_semibold)
                    guides.finishPhotoEdit(edit.id, edit.revision) { original, target ->
                        PhotoRenderer(font).renderToFile(original, model, target)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A failed preview remains pending for the next editor access.
                }
            }
        }
    }
}
