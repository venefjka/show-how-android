package app.showhow.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val prefs: PreferencesRepository) : ViewModel() {
    /** Completion is stored locally before leaving. Replaying onboarding keeps all data. */
    fun finish(then: () -> Unit) {
        viewModelScope.launch {
            prefs.setOnboardingDone(true)
            then()
        }
    }
}
