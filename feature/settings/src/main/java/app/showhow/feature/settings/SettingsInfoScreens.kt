package app.showhow.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.SettingsGroupTitle
import app.showhow.designsystem.component.SettingsPage
import app.showhow.designsystem.component.SettingsRow
import app.showhow.designsystem.theme.ShowHow
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    InformationPage("Конфиденциальность", onBack, spacing = 28) {
        val colors = ShowHow.colors
        val type = ShowHow.type
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(POLICY_TITLE, Modifier.semantics { heading() }, color = colors.textPrimary, style = type.infoTitle)
            Text(POLICY_DATE, color = colors.textSecondary, style = type.infoMeta)
            Text(POLICY_INTRO, color = colors.textPrimary, style = type.infoLead)
        }
        privacyPolicy.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(section.title, Modifier.semantics { heading() }, color = colors.textPrimary, style = type.menuTitle)
                if (section.bullets.isNotEmpty()) {
                    Column {
                        section.bullets.forEach { bullet ->
                            Row {
                                Text("•", Modifier.width(16.dp).clearAndSetSemantics {},
                                    color = colors.textPrimary, style = type.bodyDefault)
                                Text(bullet, Modifier.weight(1f), color = colors.textPrimary, style = type.bodyDefault)
                            }
                        }
                    }
                }
                section.paragraphs.forEach { paragraph ->
                    val content = buildAnnotatedString {
                        append(paragraph)
                        val start = paragraph.indexOf(DEVELOPER_EMAIL)
                        if (start >= 0) {
                            addStyle(SpanStyle(color = colors.textAccent, fontWeight = FontWeight.SemiBold),
                                start = start, end = start + DEVELOPER_EMAIL.length)
                        }
                    }
                    Text(content, color = colors.textPrimary, style = type.bodyDefault)
                }
            }
        }
    }
}

@Composable
fun LicensesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    SettingsPage("Лицензии", onBack) {
        Column(Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
            LicenseGroup.entries.forEachIndexed { index, group ->
                val components = ComponentLicense.entries.filter { it.group == group && it !in apacheLibraries }
                SettingsGroupTitle(group.title, first = index == 0)
                if (group == LicenseGroup.LIBRARIES && apacheLibraries.isNotEmpty()) {
                    SettingsRow(APACHE, subtitle = "Kotlin, AndroidX, Compose и другие",
                        onClick = { onOpen(APACHE_LIBRARIES_ID) })
                }
                components.forEachIndexed { row, component ->
                    val divider = row > 0 || (group == LicenseGroup.LIBRARIES && apacheLibraries.isNotEmpty())
                    SettingsRow(component.title, subtitle = component.license, divider = divider,
                        onClick = { onOpen(component.name) })
                }
            }
        }
    }
}

@Composable
fun LicenseScreen(id: String, onBack: () -> Unit) {
    val entry = ComponentLicense.entries.firstOrNull { it.name == id }
    val isApacheGroup = id == APACHE_LIBRARIES_ID
    val title = if (isApacheGroup) LicenseGroup.LIBRARIES.title else entry?.title
    val license = if (isApacheGroup) APACHE else entry?.license
    val asset = if (isApacheGroup) APACHE_ASSET else entry?.asset
    val assets = LocalContext.current.assets
    val notice by produceState<String?>(null, asset, assets) {
        value = if (asset == null) "Лицензия недоступна." else withContext(Dispatchers.IO) {
            try {
                assets.open("licenses/$asset").bufferedReader().use { it.readText().trim() }
            } catch (_: IOException) {
                "Не удалось открыть текст лицензии."
            }
        }
    }
    InformationPage("Лицензия", onBack, spacing = 16) {
        val colors = ShowHow.colors
        val type = ShowHow.type
        if (title != null && license != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, Modifier.semantics { heading() }, color = colors.textPrimary, style = type.infoTitle)
                Text(license, color = colors.textSecondary, style = type.infoMeta)
            }
        }
        if (isApacheGroup) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                apacheLibraries.forEach { component ->
                    Text(component.title, color = colors.textPrimary, style = type.bodyDefault)
                    component.attribution?.let {
                        Text(it, color = colors.textSecondary, style = type.infoMeta)
                    }
                }
            }
        }
        SelectionContainer {
            Box(Modifier.fillMaxWidth().background(colors.bgControl, RoundedCornerShape(16.dp)).padding(16.dp)) {
                Text(listOfNotNull(entry?.attribution, notice).joinToString("\n\n").ifBlank { "Загружаем лицензию…" },
                    color = colors.textPrimary, style = type.infoNotice)
            }
        }
    }
}

@Composable
private fun InformationPage(
    title: String,
    onBack: () -> Unit,
    spacing: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsPage(title, onBack) {
        Column(Modifier.fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.dp), content = content)
    }
}
