package app.showhow.feature.photoeditor

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.*
import app.showhow.render.EditObject
import kotlin.math.roundToInt

internal val Tool.icon: ShIcon get() = when (this) {
    Tool.Pen -> ShIcons.Pencil
    Tool.Eraser -> ShIcons.Eraser
    Tool.Arrow -> ShIcons.ArrowUpRight
    Tool.Rectangle -> ShIcons.Rectangle
    Tool.Ellipse -> ShIcons.Ellipse
    Tool.Text -> ShIcons.Type
}

internal val Tool.label get() = when (this) {
    Tool.Pen -> "Перо"
    Tool.Eraser -> "Ластик"
    Tool.Arrow -> "Стрелка"
    Tool.Rectangle -> "Прямоугольник"
    Tool.Ellipse -> "Овал"
    Tool.Text -> "Текст"
}

internal val shapes = listOf(Tool.Arrow, Tool.Rectangle, Tool.Ellipse)
internal fun Modifier.stagePill() = elevation(Elevation.InverseBar, CircleShape)
    .background(StageColors.bgStageControl, CircleShape)

@Composable
internal fun EditorControls(
    session: EditSession,
    modifier: Modifier = Modifier,
    compact: Boolean,
    onRatio: (Float) -> Unit,
    onRepeatTool: () -> Unit,
) {
    val panel = if (session.panel == Panel.Color) Panel.Tools else session.panel
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (panel) {
            Panel.Crop -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StageAction("Отмена", { session.finishCrop(false) })
                StageAction("Применить", { session.finishCrop(true) })
            }
            Panel.Tools, Panel.Shapes -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(ShIcons.Undo, "Отменить действие", session::undo,
                    style = RoundButtonStyle.Stage, enabled = session.canUndo)
                RoundIconButton(ShIcons.Redo, "Повторить действие", session::redo,
                    style = RoundButtonStyle.Stage, enabled = session.canRedo)
            }
            else -> Unit
        }
        Row(Modifier.fillMaxWidth().animateContentSize(), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(
                (if (panel == Panel.Shapes) Modifier.width(192.dp) else Modifier.weight(1f))
                    .height(64.dp).stagePill().padding(horizontal = 8.dp),
            ) {
                if (panel == Panel.Shapes) {
                    val spacing = (maxWidth - 48.dp * 3) / 2
                    val x by animateDpAsState((48.dp + spacing) * shapes.indexOf(session.tool).coerceAtLeast(0),
                        tween(240), label = "shape selection")
                    Box(Modifier.align(Alignment.CenterStart).offset(x = x).size(48.dp).background(Color.White, CircleShape))
                }
                val toolWidth = minOf(48.dp, maxWidth / 6)
                Row(Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (panel) {
                        Panel.Tools -> {
                            StageIconTool(ShIcons.Crop, "Обрезка", width = toolWidth) { session.enterCrop() }
                            for (tool in listOf(Tool.Pen, Tool.Eraser)) {
                                StageIconTool(tool.icon, tool.label, session.tool == tool, toolWidth) {
                                    if (session.tool == tool) onRepeatTool()
                                    session.use(tool)
                                }
                            }
                            val shape = session.tool.takeIf { it in shapes } ?: Tool.Arrow
                            StageIconTool(shape.icon, "Фигуры", session.tool in shapes, toolWidth) {
                                session.use(shape)
                                session.panel = Panel.Shapes
                            }
                            StageIconTool(ShIcons.Type, "Текст", session.tool == Tool.Text, toolWidth) {
                                if (session.tool == Tool.Text) onRepeatTool()
                                session.use(Tool.Text)
                            }
                            Box(Modifier.size(toolWidth, 48.dp).clickable(role = Role.Button) { session.panel = Panel.Color }
                                .semantics { contentDescription = "Цвет" }, contentAlignment = Alignment.Center) {
                                ColorDot(Color(session.color), 22, ring = true)
                            }
                        }
                        Panel.Shapes -> shapes.forEach { tool ->
                            StageIconTool(tool.icon, tool.label, session.tool == tool, drawDisc = false) {
                                if (session.tool == tool) onRepeatTool()
                                session.use(tool)
                            }
                        }
                        Panel.Crop -> {
                            StageIconTool(ShIcons.Crop, "Применить обрезку", true) { session.finishCrop(true) }
                            listOf("1:1" to 1f, "3:4" to .75f, "4:3" to 4f / 3).forEach { (label, ratio) ->
                                val active = session.cropRatio == ratio
                                Box(Modifier.size(48.dp).selectable(active, role = Role.RadioButton,
                                    onClick = { onRatio(ratio) }), contentAlignment = Alignment.Center) {
                                    Text(label, color = Color.White, style = ShowHow.type.labelLarge, maxLines = 1)
                                    if (active) Box(Modifier.align(Alignment.Center).offset(y = 15.dp).size(20.dp, 2.5.dp)
                                        .background(Color.White, CircleShape))
                                }
                            }
                        }
                        Panel.Eyedropper -> {
                            StageIconTool(ShIcons.Pipette, "Пипетка", true)
                            Text(if (compact) "Тяните к цвету" else "Тяните круг к цвету",
                                Modifier.weight(1f).padding(horizontal = 4.dp), textAlign = TextAlign.Center,
                                style = ShowHow.type.labelMedium, color = Color.White.copy(alpha = .72f))
                            StageAction("Отмена", { session.panel = Panel.Tools })
                        }
                        Panel.Color -> Unit
                    }
                }
            }
            if (panel == Panel.Shapes) {
                Spacer(Modifier.width(8.dp))
                StageAction("Назад", { session.panel = Panel.Tools })
            }
        }
    }
}

@Composable
internal fun StageAction(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    TextAction(label, onClick, color = Color.White.copy(alpha = if (enabled) 1f else .32f), enabled = enabled)
}

@Composable
internal fun ObjectBar(
    mark: EditObject,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    Row(modifier.stagePill().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (mark is EditObject.Text) RoundIconButton(ShIcons.EditLabel, "Изменить текст", onEdit,
            style = RoundButtonStyle.Stage, size = 40.dp)
        val fill = when (mark) {
            is EditObject.Text -> mark.background
            is EditObject.Ellipse -> mark.filled
            is EditObject.Rect -> mark.filled
            else -> null
        }
        if (fill != null) {
            val icon = if (mark is EditObject.Text) {
                if (fill) ShIcons.TextBg else ShIcons.TextPlain
            } else if (fill) ShIcons.FillOn else ShIcons.FillOff
            val label = if (mark is EditObject.Text) "Фон подписи" else "Заливка"
            RoundIconButton(icon, label, onToggle, Modifier.semantics { stateDescription = if (fill) "Включено" else "Выключено" },
                style = RoundButtonStyle.Stage, size = 40.dp)
        }
        RoundIconButton(ShIcons.Trash, "Удалить объект", onDelete, style = RoundButtonStyle.Stage,
            size = 40.dp, destructive = true)
    }
}

@Composable
internal fun ColorDot(color: Color, diameter: Int, ring: Boolean = false) {
    Box(Modifier.size(diameter.dp).background(color, CircleShape)
        .then(if (ring) Modifier.border(2.dp, Color.White, CircleShape) else Modifier))
}

@Composable
internal fun SizeRail(
    session: EditSession,
    modifier: Modifier,
    pulse: Float,
    viewport: IntSize,
    colorAt: (Offset) -> Color,
) {
    val steps = if (session.tool in shapes) 3 else 5
    val current = session.sizeIndex.coerceAtMost(steps - 1)
    var thumb by remember(session.tool) { mutableStateOf<Float?>(null) }
    val direction = LocalLayoutDirection.current
    Canvas(modifier.padding(start = 4.dp).width(44.dp).semantics {
        contentDescription = if (session.tool == Tool.Text) "Размер текста" else "Толщина"
        progressBarRangeInfo = ProgressBarRangeInfo((current + 1).toFloat(), 1f..steps.toFloat(), steps - 2)
        setProgress {
            session.resize(it.roundToInt().coerceIn(1, steps) - 1, true)
            true
        }
    }.pointerInput(session.tool, steps) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val inset = 14.dp.toPx()
            fun move(y: Float, apply: Boolean) {
                val fraction = (1f - (y - inset) / (size.height - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)
                thumb = fraction.takeUnless { apply }
                session.resize((fraction * (steps - 1)).roundToInt(), apply)
            }
            down.consume()
            move(down.position.y, false)
            var released = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        move(change.position.y, true)
                        released = true
                        break
                    }
                    move(change.position.y, false)
                    change.consume()
                }
            } finally {
                thumb = null
                if (!released) session.finishGesture(false)
            }
        }
    }) {
        val x = center.x
        val top = 14.dp.toPx()
        val bottom = size.height - top
        // Keep the rounded profile and align both tips with the thumb's travel.
        val left = x - 7.dp.toPx()
        val scaleY = (bottom - top).coerceAtLeast(0f) / 170.4f
        fun px(value: Float) = left + value.dp.toPx()
        fun py(value: Float) = top + value * scaleY
        val wedge = Path().apply {
            moveTo(px(0f), py(7f))
            cubicTo(px(0f), py(3.13f), px(3.13f), py(0f), px(7f), py(0f))
            cubicTo(px(10.87f), py(0f), px(14f), py(3.13f), px(14f), py(7f))
            lineTo(px(8.4f), py(169f))
            cubicTo(px(8.4f), py(169.77f), px(7.77f), py(170.4f), px(7f), py(170.4f))
            cubicTo(px(6.23f), py(170.4f), px(5.6f), py(169.77f), px(5.6f), py(169f))
            close()
        }
        val knob = Offset(x, bottom - (bottom - top) * (thumb ?: (current.toFloat() / (steps - 1))))
        val distanceFromStart = x + 4.dp.toPx()
        val photoX = if (direction == LayoutDirection.Ltr) distanceFromStart else viewport.width - distanceFromStart
        val railTop = (viewport.height - size.height) / 2
        fun tint(y: Float) = sizeRailTint(colorAt(Offset(photoX, railTop + y)))
        val alpha = .2f + pulse * .4f
        val railColors = List(17) { i -> tint(top + (bottom - top) * i / 16).copy(alpha = alpha) }
        drawPath(wedge, Brush.verticalGradient(railColors, startY = top, endY = bottom.coerceAtLeast(top + 1f)))
        val knobTint = tint(knob.y)
        val radius = when (session.tool) {
            Tool.Text -> 8f + 2f * current
            Tool.Arrow, Tool.Rectangle, Tool.Ellipse -> 4.5f + 3f * current
            else -> 4f + 1.5f * current
        }.dp.toPx()
        if (session.tool == Tool.Eraser) {
            drawCircle(knobTint.copy(alpha = StageColors.bgRail.alpha), radius, knob)
            drawCircle(knobTint, radius, knob, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        } else drawCircle(knobTint, radius, knob)
    }
}

internal fun sizeRailTint(background: Color): Color =
    if (background.luminance() > .35f) StageColors.bgStage else Color.White
