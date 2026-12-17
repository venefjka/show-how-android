package app.showhow.feature.step

import app.showhow.designsystem.component.StepPhotoThumbImage
import app.showhow.designsystem.component.stepPhotoSelection

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.GuideRules
import app.showhow.model.StepPhoto
import kotlin.math.roundToInt


@Composable
fun PhotoTrash(onClick: () -> Unit, modifier: Modifier = Modifier) {
    app.showhow.designsystem.component.RoundIconButton(
        ShIcons.Trash, "Удалить фото", onClick, modifier, size = 40.dp, destructive = true,
    )
}

/** First-photo hint: dims the photo for about 3 s; taps pass through. */
@Composable
fun PhotoHint(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(240)), exit = fadeOut(tween(450))) {
        Column(
            Modifier.fillMaxSize().background(Color(0x94151515)).padding(horizontal = 32.dp).clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Нажмите на фото,\nчтобы его изменить", style = ShowHow.type.menuTitle, color = Color.White, textAlign = TextAlign.Center)
            Text(
                "Отметьте важное стрелкой или рамкой, обрежьте лишнее", style = ShowHow.type.menuCaption.copy(fontSize = ShowHow.type.labelSmall.fontSize, lineHeight = ShowHow.type.labelSmall.lineHeight * .95f),
                color = Color.White.copy(alpha = .62f), textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * The thumbnail strip: 56 dp thumbs (selected with a white ring, others at 60 %), a dashed «+» while the
 * step has room, and «N из 4». Hold and drag a thumb to reorder; TalkBack gets «move» actions instead.
 */
@Composable
fun PhotoStrip(
    photos: List<StepPhoto>,
    selected: Int,
    importing: Int,
    onSelect: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    addAnchor: Modifier = Modifier,
) {
    val pitchPx = with(LocalDensity.current) { 64.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    var dragging by remember { mutableIntStateOf(-1) }
    var dx by remember { mutableFloatStateOf(0f) }
    val target = if (dragging < 0) -1 else (dragging + (dx / pitchPx).roundToInt()).coerceIn(0, photos.size - 1)
    val currentOnMove by rememberUpdatedState(onMove)
    Row(modifier.height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        photos.forEachIndexed { i, p ->
            val shift = when {
                dragging < 0 || i == dragging -> 0f
                target > dragging && i in (dragging + 1)..target -> -pitchPx
                target < dragging && i in target until dragging -> pitchPx
                else -> 0f
            }
            val animShift by animateDpAsState(with(LocalDensity.current) { shift.toDp() }, tween(180), label = "shift")
            val on = i == selected
            val moves = buildList {
                if (i > 0) add(CustomAccessibilityAction("Переместить влево") { onMove(i, i - 1); true })
                if (i < photos.size - 1) add(CustomAccessibilityAction("Переместить вправо") { onMove(i, i + 1); true })
            }
            Box(
                Modifier.size(56.dp).zIndex(if (i == dragging) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (i == dragging) dx else animShift.toPx()
                        val lift = if (i == dragging) 1.06f else 1f
                        scaleX = lift; scaleY = lift
                    }
                    .stepPhotoSelection(highlighted = on || i == dragging, showRing = on && dragging < 0)
                    .pointerInput(photos.size, i) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); dragging = i; dx = 0f },
                            onDrag = { c, d -> c.consume(); dx += d.x },
                            onDragEnd = { val from = dragging; val to = target; dragging = -1; dx = 0f; if (from >= 0 && to != from) currentOnMove(from, to) },
                            onDragCancel = { dragging = -1; dx = 0f },
                        )
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Выбрать") { onSelect(i) }
                    .semantics {
                        contentDescription = "Фото ${i + 1}"
                        this.selected = on
                        customActions = moves
                    },
            ) {
                StepPhotoThumbImage(p.imagePath)
            }
        }
        repeat(importing.coerceAtMost(GuideRules.MAX_PHOTOS_PER_STEP - photos.size)) {
            // A photo being added keeps its place (no layout jump).
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(StageColors.bgStageControl).semantics { contentDescription = "Фото добавляется" })
        }
        if (photos.size + importing < GuideRules.MAX_PHOTOS_PER_STEP) {
            Box(
                addAnchor.size(56.dp).dashedOutline(12.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = null, onClick = onAdd)
                    .semantics { contentDescription = "Добавить фото" },
                contentAlignment = Alignment.Center,
            ) { Icon(ShIcons.Plus, null, StageColors.iconOnStage, size = 24.dp) }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "${photos.size} из ${GuideRules.MAX_PHOTOS_PER_STEP}", style = ShowHow.type.listMeta, color = StageColors.textOnStageMuted,
            modifier = Modifier.semantics { contentDescription = "${photos.size} фото из ${GuideRules.MAX_PHOTOS_PER_STEP}" },
        )
    }
}

/** 1.5 dp dashed `stageOutline` (the «+» tile and the empty-step box). */
fun Modifier.dashedOutline(radius: Dp) = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(
        StageColors.borderStageOutline, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(radius.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}

/**
 * A 48 dp pill on the dark stage: «Все шаги», «Из галереи» (`stageControl`, white label) or the primary
 * white «Снять». Padding follows the icon's visible outline: 16 on the icon side, 18 on the other.
 */

