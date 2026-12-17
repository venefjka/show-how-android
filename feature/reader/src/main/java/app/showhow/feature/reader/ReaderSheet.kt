package app.showhow.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.showhow.designsystem.component.DescriptionTypography
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.component.StepSheetFrame
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.Guide

@Composable
internal fun ReaderSheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth().background(StageColors.bgStage), propagateMinConstraints = true) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = StepSheetFrame.TopRadius, topEnd = StepSheetFrame.TopRadius))
                .background(ShowHow.colors.bgSurface).padding(horizontal = 20.dp),
            content = content,
        )
    }
}

@Composable
internal fun ContentsIntro(guide: Guide, folderName: String?) {
    val c = ShowHow.colors
    val t = ShowHow.type
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ShIcons.Folder, null, c.textSecondary, size = 16.dp)
        Text(folderName ?: "Без папки", style = t.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = c.textSecondary)
    }
    Spacer(Modifier.height(8.dp))
    ReadingTitle(guide.title.ifBlank { "Без названия" })
    if (guide.description.isNotBlank()) {
        val style = t.bodyDefault.copy(lineHeight = 23.sp)
        val typography = remember(style) { DescriptionTypography(style) }
        Spacer(Modifier.height(with(LocalDensity.current) { typography.paragraphGap.toDp() }))
        ReadDescription(guide.description, typography, style)
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
internal fun StepText(item: ReadStep, index: Int, count: Int) {
    val c = ShowHow.colors
    val t = ShowHow.type
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Шаг ${index + 1} из $count", Modifier.weight(1f),
            style = t.labelSmall.copy(fontFeatureSettings = "tnum"), color = c.textPrimary)
        if (!item.section.isNullOrBlank()) {
            Text(item.section, Modifier.weight(1f), textAlign = TextAlign.End,
                style = t.labelSmall.copy(fontWeight = FontWeight.Medium), color = c.textSecondary,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(10.dp))
    val progress = (index + 1).toFloat() / count
    Box(
        Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.bgSubtle)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(c.accentPrimary))
    }
    if (item.step.title.isNotBlank()) {
        Spacer(Modifier.height(12.dp))
        ReadingTitle(item.step.title)
    }
    if (item.step.description.isNotBlank()) {
        val bodyStyle = t.bodyDefault.copy(fontSize = 18.sp, lineHeight = 27.sp)
        val typography = remember(bodyStyle) { DescriptionTypography(bodyStyle) }
        val paragraphGap = with(LocalDensity.current) { typography.paragraphGap.toDp() }
        Spacer(Modifier.height(if (item.step.title.isBlank()) 12.dp else paragraphGap))
        ReadDescription(item.step.description, typography, bodyStyle)
    }
}

@Composable
private fun ReadDescription(value: String, typography: DescriptionTypography, style: androidx.compose.ui.text.TextStyle) {
    val original = remember(value) { AnnotatedString(value) }
    Text(remember(value, typography) { typography.format(value) },
        Modifier.semantics { text = original }, style = style, color = ShowHow.colors.textPrimary)
}

@Composable
private fun ReadingTitle(title: String) {
    Text(title, Modifier.semantics { heading() }, color = ShowHow.colors.textPrimary,
        style = ShowHow.type.labelLarge.copy(fontSize = 28.sp, lineHeight = 34.sp,
            fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em))
}
