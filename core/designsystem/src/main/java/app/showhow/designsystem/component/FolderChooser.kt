package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow
import coil3.compose.AsyncImage
import java.io.File

@Composable
fun FolderChooserAction(
    label: String,
    icon: ShIcon,
    separated: Boolean,
    onClick: () -> Unit,
    current: Boolean? = null,
) {
    val c = ShowHow.colors
    if (separated) Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        .height(1.dp).background(c.borderDivider))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (current != null) selected = current }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp, 36.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, c.iconPrimary, size = 24.dp)
        }
        Text(label, Modifier.weight(1f), style = ShowHow.type.menuTitle, color = c.textPrimary)
        if (current == true) Icon(ShIcons.Check, "Выбрано", c.iconPrimary, size = 20.dp)
    }
}

@Composable
fun FolderChooser(
    modifier: Modifier = Modifier,
    folders: @Composable ColumnScope.() -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    PopupPanel(modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = folders)
        footer()
    }
}

@Composable
fun FolderChooserRow(name: String, countLabel: String, hasGuides: Boolean, coverPath: String?, current: Boolean, onClick: () -> Unit) {
    val c = ShowHow.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).semantics { selected = current }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hasGuides) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(ShIcons.Folder, null, c.iconPrimary, size = 24.dp) }
        } else {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))) {
                if (coverPath == null) NoCover(Modifier.fillMaxSize())
                else AsyncImage(File(coverPath), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(name, style = if (current) ShowHow.type.menuTitle.copy(fontWeight = FontWeight.Bold) else ShowHow.type.menuTitle,
                color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(countLabel, style = ShowHow.type.menuCaption, color = c.textSecondary)
        }
        if (current) Icon(ShIcons.Check, "Текущая папка", c.iconPrimary, size = 20.dp)
    }
}
