package app.showhow.data.repo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.showhow.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** «Preferences»: onboarding done, theme, last opened step per guide. */
class PreferencesRepository(private val store: DataStore<Preferences>) {
    val onboardingDone: Flow<Boolean> = store.data.map { it[ONBOARDING] ?: false }
    val debugWelcomeInstalled: Flow<Boolean> = store.data.map { it[DEBUG_WELCOME_INSTALLED] ?: false }
    val theme: Flow<ThemePreference> = store.data.map { p ->
        p[THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() } ?: ThemePreference.SYSTEM
    }

    suspend fun setOnboardingDone(done: Boolean) = store.edit { it[ONBOARDING] = done }
    suspend fun markDebugWelcomeInstalled() = store.edit { it[DEBUG_WELCOME_INSTALLED] = true }
    suspend fun setTheme(theme: ThemePreference) = store.edit { it[THEME] = theme.name }

    /** «Продолжить» keeps only the last opened step (S08 resume rule). */
    fun lastStep(guideId: String): Flow<String?> = store.data.map { it[lastStepKey(guideId)] }
    suspend fun setLastStep(guideId: String, stepId: String) = store.edit { it[lastStepKey(guideId)] = stepId }
    /** «Готово» on the last step clears it. */
    suspend fun clearLastStep(guideId: String) = store.edit { it.remove(lastStepKey(guideId)) }

    /** S06: the «tap the photo to edit it» hint is shown once per guide, on its first step that gets a photo. */
    fun photoHintShown(guideId: String): Flow<Boolean> = store.data.map { it[photoHintKey(guideId)] ?: false }
    suspend fun setPhotoHintShown(guideId: String) = store.edit { it[photoHintKey(guideId)] = true }

    /** Drops the values of guides that no longer exist (run at start; deletion does not reach here). */
    suspend fun keepLastStepsOf(guideIds: Set<String>) = store.edit { prefs ->
        prefs.asMap().keys.filter { k ->
            listOf(LAST_STEP, PHOTO_HINT).any { k.name.startsWith(it) && k.name.removePrefix(it) !in guideIds }
        }.forEach { prefs.remove(it) }
    }

    private fun lastStepKey(guideId: String) = stringPreferencesKey("$LAST_STEP$guideId")
    private fun photoHintKey(guideId: String) = booleanPreferencesKey("$PHOTO_HINT$guideId")

    private companion object {
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val DEBUG_WELCOME_INSTALLED = booleanPreferencesKey("debug_welcome_pen_annotations_v2_installed")
        val THEME = stringPreferencesKey("theme")
        const val LAST_STEP = "last_step_"
        const val PHOTO_HINT = "photo_hint_"
    }
}
