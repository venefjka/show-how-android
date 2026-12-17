package app.showhow.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.Notice
import app.showhow.designsystem.component.NoticeTimeout
import app.showhow.designsystem.component.PaperStackMark
import app.showhow.designsystem.component.SettingsGroupTitle
import app.showhow.designsystem.component.SettingsPage
import app.showhow.designsystem.component.SettingsRow
import app.showhow.designsystem.component.SettingsThemeSwitch
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.component.TextAction
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ThemeMode

internal const val DEVELOPER_EMAIL = "venefjka@gmail.com"

@Composable
fun SettingsScreen(
    theme: ThemeMode,
    onTheme: (ThemeMode, onFailure: () -> Unit) -> Unit,
    onBack: () -> Unit,
    onReplay: () -> Unit,
    onPrivacy: () -> Unit,
    onLicenses: () -> Unit,
    onDebug: (() -> Unit)?,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SettingsContent(
        theme, state, { mode -> onTheme(mode) { viewModel.showNotice("Не удалось сохранить тему.") } }, onBack, onReplay,
        onContact = {
            try {
                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", DEVELOPER_EMAIL, null)))
            } catch (_: ActivityNotFoundException) {
                viewModel.showNotice("Почтовое приложение недоступно. ${DEVELOPER_EMAIL}")
            } catch (_: SecurityException) {
                viewModel.showNotice("Не удалось открыть почту. ${DEVELOPER_EMAIL}")
            }
        },
        onPrivacy = onPrivacy,
        onLicenses = onLicenses,
        onDebug = onDebug,
        onCacheAction = if (state.bytes == null) viewModel::measure else viewModel::clear,
        onDismissNotice = { viewModel.showNotice(null) },
    )
}

@Composable
internal fun SettingsContent(
    theme: ThemeMode,
    state: SettingsState,
    onTheme: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    onReplay: () -> Unit,
    onContact: () -> Unit,
    onPrivacy: () -> Unit,
    onLicenses: () -> Unit,
    onDebug: (() -> Unit)?,
    onCacheAction: () -> Unit,
    onDismissNotice: () -> Unit,
) {
    val colors = ShowHow.colors
    NoticeTimeout(state.notice, onDismissNotice)
    SettingsPage("Настройки", onBack, overlay = {
        state.notice?.let {
            Box(Modifier.align(Alignment.BottomCenter).padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Notice(it, onDismiss = onDismissNotice)
            }
        }
    }) {
        SettingsGroupTitle("Тема", first = true)
        SettingsThemeSwitch(theme, onTheme, Modifier.padding(horizontal = 20.dp))

        SettingsGroupTitle("Память")
        val bytes = state.bytes
        val status = when {
            state.loading -> "Проверяем…"
            state.clearing -> "Очищаем…"
            bytes == null -> "Не удалось проверить"
            else -> formatCacheSize(bytes)
        }
        val action = when (bytes) {
            null -> if (state.loading) "Очистить" else "Повторить"
            0L -> "Пусто"
            else -> "Очистить"
        }
        val canClear = !state.loading && !state.clearing && bytes != 0L
        val actionColor = when {
            !canClear -> colors.textPlaceholder
            bytes != null && !colors.isDark -> colors.textActionDestructive
            else -> colors.textAccent
        }
        SettingsRow("Временные файлы", ShIcons.Eraser, status, action = {
            TextAction(action, onCacheAction, color = actionColor,
                enabled = canClear, horizontalPadding = 12.dp)
        })
        Text("Копии PDF. Инструкции, черновики, фото и пометки на них не удаляются.",
            Modifier.padding(start = 72.dp, end = 20.dp, top = 2.dp),
            color = colors.textSecondary, style = ShowHow.type.listMeta)

        SettingsGroupTitle("Помощь")
        SettingsRow("Показать знакомство", ShIcons.Replay, onClick = onReplay)
        SettingsRow("Написать разработчику", ShIcons.Mail, divider = true, onClick = onContact)
        SettingsGroupTitle("О приложении")
        SettingsRow("Политика конфиденциальности", ShIcons.Shield, onClick = onPrivacy)
        SettingsRow("Лицензии", ShIcons.Book, divider = true, onClick = onLicenses)
        if (onDebug != null) SettingsRow("Дебаг-настройки", ShIcons.Settings, divider = true, onClick = onDebug)

        Spacer(Modifier.weight(1f, fill = true))
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PaperStackMark()
                Text("Show How", color = colors.textPrimary, style = ShowHow.type.settingsWordmark)
            }
            state.version?.let { Text("версия $it", color = colors.textSecondary, style = ShowHow.type.listMeta) }
        }
    }
}
