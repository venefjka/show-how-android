package app.showhow.feature.constructor

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow

@Composable
internal fun ConstructorCapsule(folder: String, enabled: Boolean, hugging: Boolean, onFolder: () -> Unit, done: () -> Unit) {
    val c = ShowHow.colors
    val hug = rememberCapsuleHug()
    Capsule(Modifier.fillMaxWidth(), spacing = 2.dp, hug = hug, hugging = hugging) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.heightIn(min = 48.dp).hugTarget(hug).clip(CircleShape)
                    .clickable(interactionSource = null, indication = null,
                        role = Role.Button, onClickLabel = "Выбрать папку", onClick = onFolder)
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(ShIcons.Folder, null, c.iconPrimary, size = 20.dp)
                Text(folder, style = ShowHow.type.labelMedium, color = c.textPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        PrimaryButton("Готово", done, Modifier.hugAway(hugging),
            leadingIcon = ShIcons.Check, enabled = enabled, iconSidePadding = 16.dp)
    }
}

@Composable
internal fun ConstructorUndoCapsule(action: ConstructorUndo, undo: () -> Unit) {
    val c = ShowHow.colors
    val remaining = remember(action) { (action.visibleUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0) }
    val fade = rememberUndoFade(action, remaining,
        fadeMillis = if (action.imported.isEmpty()) DeletionUndoTiming.FADE_MS else 600)
    Capsule(Modifier.fillMaxWidth(), spacing = 2.dp) {
        Text(action.label, Modifier.weight(1f).padding(start = 12.dp).then(fade)
            .semantics { liveRegion = LiveRegionMode.Polite }, style = ShowHow.type.labelMedium, color = c.textPrimary)
        Row(
            fade.height(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = undo).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ShIcons.Undo, null, c.accentPrimary, size = 18.dp)
            Text("Отменить", style = ShowHow.type.labelMedium, color = c.accentPrimary)
        }
    }
}

@Composable
internal fun FolderPanel(
    selected: String?,
    folders: List<FolderChoice>,
    onSelect: (String?) -> Unit,
) {
    FolderChooser(Modifier.heightIn(max = 300.dp), folders = {
        folders.forEach { choice ->
            val folder = choice.folder
            FolderChooserRow(folder.name, guideCountLabel(folder.guideCount), folder.guideCount > 0,
                choice.coverPath, folder.id == selected) { onSelect(folder.id) }
        }
    }) {
        FolderChooserAction("Без папки", ShIcons.Folder, separated = folders.isNotEmpty(),
            onClick = { onSelect(null) }, current = selected == null)
    }
}

@Composable
internal fun MoveCapsule(label: String, up: (() -> Unit)?, down: (() -> Unit)?, done: () -> Unit) {
    val c = ShowHow.colors
    PopupPanel(Modifier.fillMaxWidth(), radius = 32.dp) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, Modifier.weight(1f).padding(start = 8.dp), style = ShowHow.type.labelMedium,
                color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RoundIconButton(ShIcons.ChevronDown, "Переместить выше", { up?.invoke() },
                Modifier.rotate(180f), style = RoundButtonStyle.Control, enabled = up != null)
            RoundIconButton(ShIcons.ChevronDown, "Переместить ниже", { down?.invoke() },
                style = RoundButtonStyle.Control, enabled = down != null)
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).background(c.textPrimary)
                    .clickable(role = Role.Button, onClick = done).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Готово", style = ShowHow.type.labelMedium, color = c.bgCanvas)
            }
        }
    }
}

