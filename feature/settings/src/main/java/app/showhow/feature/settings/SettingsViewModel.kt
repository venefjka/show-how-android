package app.showhow.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.files.TemporaryFiles
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class SettingsState(
    val version: String? = null,
    val bytes: Long? = null,
    val loading: Boolean = true,
    val clearing: Boolean = false,
    val notice: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val files: TemporaryFiles,
    @ApplicationContext context: Context,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsState())
    internal val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val version = withContext(Dispatchers.IO) {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }
            mutableState.update { it.copy(version = version) }
        }
        measure()
    }

    internal fun measure() {
        mutableState.update { it.copy(loading = true) }
        viewModelScope.launch {
            try {
                val bytes = files.size()
                mutableState.update { it.copy(bytes = bytes, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(bytes = null, loading = false) }
            }
        }
    }

    internal fun clear() {
        val before = mutableState.value
        val bytes = before.bytes ?: return
        if (before.loading || before.clearing || bytes == 0L) return
        mutableState.update { it.copy(clearing = true, notice = null) }
        viewModelScope.launch {
            try {
                val result = files.clear()
                val message = if (result.failed) "Не удалось удалить часть временных файлов."
                    else if (result.freedBytes > 0) "Освобождено ${formatCacheSize(result.freedBytes)}"
                    else "Временные файлы очищены"
                mutableState.update { it.copy(bytes = result.remaining, clearing = false, notice = message) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(clearing = false, notice = "Не удалось очистить временные файлы.") }
                measure()
            }
        }
    }

    internal fun showNotice(message: String?) {
        mutableState.update { it.copy(notice = message) }
    }
}

internal fun formatCacheSize(bytes: Long): String {
    if (bytes == 0L) return "0 МБ"
    val unit = when {
        bytes >= (1L shl 30) -> "ГБ" to (1L shl 30)
        bytes >= (1L shl 20) -> "МБ" to (1L shl 20)
        bytes >= (1L shl 10) -> "КБ" to (1L shl 10)
        else -> "Б" to 1L
    }
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru")).apply {
        maximumFractionDigits = if (unit.second == 1L) 0 else 1
    }
    return "${format.format(bytes.toDouble() / unit.second)} ${unit.first}"
}
