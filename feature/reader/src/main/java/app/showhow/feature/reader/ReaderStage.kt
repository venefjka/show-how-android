package app.showhow.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.StepPhoto

@Composable
internal fun ReaderHeader(
    contents: Boolean,
    laterStep: Boolean,
    onBack: () -> Unit,
    onPdf: () -> Unit,
    onEdit: () -> Unit,
    editEnabled: Boolean = true,
) {
    Header(HeaderStyle.Stage) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (laterStep) StagePill(ShIcons.Back, "Содержание", onBack, leadingPadding = 14.dp)
            else RoundIconButton(ShIcons.Back, if (contents) "Назад" else "Содержание", onBack, style = RoundButtonStyle.Stage)
            Spacer(Modifier.weight(1f))
            if (contents) RoundIconButton(ShIcons.FileText, "Предпросмотр PDF", onPdf, style = RoundButtonStyle.Stage)
            RoundIconButton(ShIcons.Pencil, if (contents) "Редактировать инструкцию" else "Редактировать шаг", onEdit,
                style = RoundButtonStyle.Stage, enabled = editEnabled)
        }
    }
}

@Composable
internal fun ReaderStage(
    coverPath: String?,
    photos: List<StepPhoto>,
    selectedIndex: Int,
    photoHeight: Dp,
    headerBottom: Dp,
    onSelect: (Int) -> Unit,
    photoModifier: Modifier = Modifier,
    onOpenPhoto: () -> Unit = {},
) {
    val photo = photos.getOrNull(selectedIndex)
    val path = photo?.imagePath ?: coverPath
    Column(Modifier.fillMaxWidth().background(StageColors.bgStage)) {
        Spacer(Modifier.height(headerBottom + if (path == null) StepSheetFrame.HeaderGap else StagePhotoFrame.HeaderGap))
        if (path != null) {
            val swipes = if (photos.size > 1) Modifier.editorSwipe(photo?.id) { delta ->
                val next = selectedIndex + delta
                if (next in photos.indices) onSelect(next)
            } else Modifier
            LetterboxPhoto(
                path, if (photo == null) "Обложка инструкции" else "Фото ${selectedIndex + 1} из ${photos.size}",
                Modifier.fillMaxWidth().padding(horizontal = StagePhotoFrame.SideInset).height(photoHeight)
                    .clip(RoundedCornerShape(StagePhotoFrame.Radius))
                    .then(photoModifier).then(swipes)
                    .clickable(role = Role.Button, onClickLabel = "Открыть на весь экран", onClick = onOpenPhoto),
            )
            if (photos.size > 1) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    photos.forEachIndexed { index, thumbnail ->
                        val current = index == selectedIndex
                        Box(
                            Modifier.size(56.dp).stepPhotoSelection(current, current)
                                .clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onSelect(index) }
                                .semantics { contentDescription = "Фото ${index + 1}"; selected = current },
                        ) {
                            StepPhotoThumbImage(thumbnail.imagePath)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
