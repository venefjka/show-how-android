package app.showhow.designsystem.component

import android.icu.text.PluralRules
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.Block
import coil3.compose.AsyncImage
import java.io.File
import java.util.Locale

data class FeedRow(val block: Block, val count: Int)

fun feedRows(blocks: List<Block>): List<FeedRow> {
    var stepsAfter = 0
    var stepNumber = blocks.count { it is Block.Step }
    return blocks.asReversed().map { block ->
        when (block) {
            is Block.Section -> FeedRow(block, stepsAfter).also { stepsAfter = 0 }
            is Block.Step -> FeedRow(block, stepNumber--).also { stepsAfter++ }
        }
    }.asReversed()
}

private val russianPlurals = PluralRules.forLocale(Locale.forLanguageTag("ru"))

fun guideCountLabel(count: Int): String {
    val unit = when (russianPlurals.select(count.toDouble())) {
        "one" -> "инструкция"
        "few" -> "инструкции"
        else -> "инструкций"
    }
    return "$count $unit"
}

fun stepCountLabel(count: Int): String {
    val unit = when (russianPlurals.select(count.toDouble())) {
        "one" -> "шаг"
        "few" -> "шага"
        else -> "шагов"
    }
    return "$count $unit"
}

fun sectionStepCount(count: Int): String = if (count == 0) "пусто" else stepCountLabel(count)

data class RowActions(
    val onOpen: () -> Unit,
    val onMenu: () -> Unit,
    val onDragStart: () -> Unit,
    val onDrag: (Float) -> Unit,
    val onDragEnd: (Boolean) -> Unit,
)

@Composable
fun GuideFeedRow(
    row: FeedRow,
    first: Boolean,
    selected: Boolean,
    recent: Boolean,
    offset: Float,
    actions: RowActions? = null,
    showMenu: Boolean,
    enabled: Boolean,
    drawRail: Boolean = true,
    last: Boolean = false,
    liftShadow: Boolean = true,
    contentShift: () -> Float = { 0f },
    onRead: (() -> Unit)? = null,
    markerBackground: Color? = null,
    animateLift: Boolean = false,
) {
    val c = ShowHow.colors
    val markerFill = markerBackground ?: c.bgCanvas
    val type = ShowHow.type
    val shape = RoundedCornerShape(20.dp)
    val step = row.block as? Block.Step
    val section = row.block as? Block.Section
    val liftTarget = if (selected) 1f else 0f
    val lift = if (animateLift) {
        animateFloatAsState(liftTarget, tween(180, easing = FocusMenuEasing), label = "row lift").value
    } else liftTarget
    val hasMenu = showMenu && actions != null
    val menuFraction = if (hasMenu) 1f - lift else 0f
    val interaction = if (step != null && onRead != null) {
        Modifier.clickable(role = Role.Button, onClickLabel = "Открыть шаг", onClick = onRead)
    } else if (enabled && showMenu && actions != null) {
        Modifier.tapHoldDrag(
            tap = if (step != null) actions.onOpen else null,
            openMenu = actions.onMenu,
            startHold = actions.onDragStart,
            move = { actions.onDrag(it.y) },
            finishHold = actions.onDragEnd,
        )
    } else Modifier
    Box(if (drawRail) feedRail(startAtCenter = first, endAtCenter = last) else Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().then(interaction).graphicsLayer { translationY = offset }
                .heightIn(min = if (step != null) 72.dp else 60.dp)
                .padding(start = 20.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp)
                    .then(if (step != null) Modifier.background(lerp(markerFill, c.textPrimary, lift), CircleShape)
                        .border(1.5.dp, lerp(c.borderMarker, c.textPrimary, lift), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (step != null) {
                    Text(row.count.toString(), color = lerp(c.textPrimary, c.bgCanvas, lift),
                        style = type.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                } else {
                    Box(Modifier.size(24.dp).background(markerFill, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).background(c.textPrimary, RoundedCornerShape(4.dp)))
                    }
                }
            }
            Box(
                Modifier.weight(1f).padding(start = 8.dp * lift, end = 12.dp * lift),
            ) {
                if (recent && lift < 1f) Box(Modifier.matchParentSize()
                    .background(c.accentPrimary.copy(alpha = 0.07f * (1f - lift)), shape))
                if (lift > 0f) Box(Modifier.matchParentSize().graphicsLayer {
                    alpha = lift
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.then(if (liftShadow) Modifier.focusMenuShadow() else Modifier)
                    .background(c.bgSurface, shape))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val body = Modifier.weight(1f)
                        .graphicsLayer { translationX = contentShift() }
                        .then(if (section != null) Modifier.semantics { heading() } else Modifier)
                        .padding(start = 8.dp, top = 6.dp, bottom = 6.dp,
                            end = if (showMenu) 12.dp - 4.dp * (1f - lift) else 12.dp)
                    Row(body.heightIn(min = if (step != null) 60.dp else 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (step != null) {
                            StepThumbnail(step)
                            val hasTitle = step.title.isNotBlank()
                            Text(step.title.ifBlank { step.description.ifBlank { "Только фото" } },
                                style = if (hasTitle) type.labelLarge else type.bodyDefault.copy(lineHeight = 20.sp),
                                color = if (hasTitle) c.textPrimary else c.textSecondary,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        } else if (section != null) {
                            Text(section.title.ifBlank { "Название раздела" }, Modifier.weight(1f, fill = false),
                                style = type.labelLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.01f).em),
                                color = if (section.title.isBlank()) c.textPlaceholder else c.textPrimary,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(sectionStepCount(row.count),
                                style = type.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = c.textSecondary, maxLines = 1)
                        }
                    }
                    if (actions != null && menuFraction > 0f) Box(
                        Modifier.size(48.dp * menuFraction, 48.dp).clip(CircleShape)
                            .graphicsLayer { alpha = menuFraction }
                            .clickable(enabled = enabled && lift == 0f, role = Role.Button, onClick = actions.onMenu),
                        contentAlignment = Alignment.Center,
                    ) {
                        val label = if (section != null) "Действия: раздел ${section.title}" else "Действия: шаг ${row.count}"
                        Icon(ShIcons.More, label, c.borderOutline, size = 20.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepThumbnail(step: Block.Step) {
    val photo = step.photos.firstOrNull()
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) {
        NoCover(Modifier.matchParentSize())
        if (photo != null) AsyncImage(
            model = File(photo.imagePath), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
fun feedRail(
    startAtCenter: Boolean = false,
    endAtCenter: Boolean = false,
    centerShift: () -> Float = { 0f },
): Modifier {
    val color = ShowHow.colors.borderRail
    return Modifier.fillMaxWidth().drawBehind {
        val x = 40.dp.toPx()
        val top = if (startAtCenter) center.y else 0f
        val bottom = if (endAtCenter) (center.y + centerShift()).coerceIn(0f, size.height) else size.height
        drawLine(color, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
    }
}

