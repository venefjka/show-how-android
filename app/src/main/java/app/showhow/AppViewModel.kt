package app.showhow

import android.app.Application
import android.content.pm.ApplicationInfo
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.PreferencesRepository
import app.showhow.model.ThemePreference
import app.showhow.render.EditModel
import app.showhow.render.PhotoRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Where the app opens after S00: S01 on the first launch, S02 after. */
enum class StartScreen { ONBOARDING, LIBRARY }

@HiltViewModel
class AppViewModel @Inject constructor(
    private val application: Application,
    private val prefs: PreferencesRepository,
    private val db: ShowHowDatabase,
    private val guides: GuideRepository,
) : ViewModel() {
    val theme: StateFlow<ThemePreference?> = prefs.theme.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _start = MutableStateFlow<StartScreen?>(null)
    /** Null while S00 shows: the database is opened (migrations included) and the preferences read. */
    val start: StateFlow<StartScreen?> = _start.asStateFlow()

    private var initializing = false

    internal fun initialize(launchedAt: Long, minimumMs: Long) {
        if (initializing) return
        initializing = true
        viewModelScope.launch {
            val onboarded = prefs.onboardingDone.first()
            theme.first { it != null }
            withContext(Dispatchers.IO) { db.openHelper.writableDatabase } // opens and migrates
            val debug = application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            // Debug installs once even if Android restored an existing library.
            if (debug) {
                if (!prefs.debugWelcomeInstalled.first()) installWelcomeGuide(DEBUG_WELCOME_GUIDE_ID)
            } else if (!onboarded) {
                installWelcomeGuide()
            }
            val remaining = minimumMs - (android.os.SystemClock.uptimeMillis() - launchedAt)
            if (remaining > 0) delay(remaining)
            _start.value = if (onboarded) StartScreen.LIBRARY else StartScreen.ONBOARDING
        }
    }

    private suspend fun installWelcomeGuide(debugGuideId: String? = null) {
        try {
            val renderer = PhotoRenderer()
            guides.installStarterGuide(
                WELCOME_GUIDE_TITLE,
                WELCOME_GUIDE_DESCRIPTION,
                welcomeGuideSections(application.assets),
                debugGuideId = debugGuideId,
                folderName = WELCOME_GUIDE_FOLDER,
            ) { original, editJson, target ->
                renderer.renderToFile(
                    original, EditModel.fromJson(editJson), target, format = Bitmap.CompressFormat.PNG,
                )
            }
            if (debugGuideId != null) prefs.markDebugWelcomeInstalled()
        } catch (error: IOException) {
            Log.w("ShowHow", "Could not import the welcome guide screenshots", error)
        } catch (error: SQLiteException) {
            Log.w("ShowHow", "Could not save the welcome guide", error)
        }
    }

    private companion object {
        const val DEBUG_WELCOME_GUIDE_ID = "1dea5435-dd1f-4457-a178-9c4707535d61"
    }

    fun setTheme(theme: ThemePreference, onFailure: () -> Unit) {
        viewModelScope.launch {
            try {
                prefs.setTheme(theme)
            } catch (_: IOException) {
                onFailure()
            }
        }
    }
}
