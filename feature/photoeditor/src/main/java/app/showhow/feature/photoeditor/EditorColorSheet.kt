package app.showhow.feature.photoeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.StageIconTool
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.elevation
import kotlin.math.abs

@Composable
internal fun EditorColorSheet(session: EditSession, compact: Boolean, modifier: Modifier) {
    val old = Color(session.color)
    val hsv = remember(session) { FloatArray(3).also { android.graphics.Color.colorToHSV(session.color, it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    var tone by remember { mutableFloatStateOf(hsv[2]) }
    var opacity by remember { mutableFloatStateOf(old.alpha) }
    val shape = RoundedCornerShape(32.dp)
    fun update(finish: Boolean) = session.recolor(Color.hsv(hue, saturation, tone, opacity).toArgb(), finish)
    fun close() {
        session.finishColor()
        session.panel = Panel.Tools
    }
    Column(modifier.elevation(Elevation.InverseBar, shape).background(StageColors.bgStageControl, shape)
        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
        Box(Modifier.fillMaxWidth().height(20.dp).semantics {
            contentDescription = "Закрыть выбор цвета"
            onClick { close(); true }
        }.pointerInput(session) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                var dy = 0f
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    dy = change.position.y - down.position.y
                    if (!change.pressed) {
                        if (dy >= 0f || abs(dy) < viewConfiguration.touchSlop) close()
                        break
                    }
                    change.consume()
                }
            }
        }, contentAlignment = Alignment.TopCenter) {
            Box(Modifier.padding(top = 8.dp).size(32.dp, 4.dp)
                .background(StageColors.bgSheetHandleOnStage, RoundedCornerShape(2.dp)))
        }
        ColorTrack("Оттенок", hue / 360f, Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }),
            Color.hsv(hue, 1f, 1f)) { f, done ->
            hue = f * 360f
            update(done)
        }
        Spacer(Modifier.height(4.dp))
        ColorTrack("Непрозрачность", opacity, Brush.horizontalGradient(listOf(old.copy(alpha = 0f), old.copy(alpha = 1f))),
            old, checkerboard = true) { f, done ->
            opacity = f
            update(done)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(if (compact) 132.dp else 180.dp)
            .clip(RoundedCornerShape(24.dp)).semantics {
                contentDescription = "Тон цвета"
                customActions = listOf(
                    CustomAccessibilityAction("Светлее") { tone = (tone + .1f).coerceAtMost(1f); update(true); true },
                    CustomAccessibilityAction("Темнее") { tone = (tone - .1f).coerceAtLeast(0f); update(true); true },
                    CustomAccessibilityAction("Насыщеннее") { saturation = (saturation + .1f).coerceAtMost(1f); update(true); true },
                    CustomAccessibilityAction("Менее насыщенный") { saturation = (saturation - .1f).coerceAtLeast(0f); update(true); true },
                )
            }.colorGesture { x, y, done -> saturation = x; tone = 1f - y; update(done) }) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val r = 10.dp.toPx()
            val p = Offset((size.width - 2 * r) * saturation + r,
                (size.height - 2 * r) * (1f - tone) + r)
            drawCircle(Color.hsv(hue, saturation, tone), r, p)
            drawCircle(Color.White, r - 1.dp.toPx(), p, style = Stroke(2.dp.toPx()))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ColorDot(old, 32, ring = true) }
            val presets = listOf(
                StageColors.annotationGreen to "Зелёный", StageColors.annotationBlue to "Синий",
                StageColors.annotationCoral to "Коралловый", Color.White to "Белый", StageColors.bgStage to "Чёрный",
            )
            for ((color, description) in presets) Box(Modifier.weight(1f).height(48.dp)
                .clickable(role = Role.Button) { session.recolor(color.toArgb(), true); close() }
                .semantics { contentDescription = description }, contentAlignment = Alignment.Center) { ColorDot(color, 22) }
            StageIconTool(ShIcons.Pipette, "Пипетка") {
                session.finishColor()
                session.panel = Panel.Eyedropper
            }
        }
    }
}

@Composable
private fun ColorTrack(
    label: String, value: Float, color: Brush, thumb: Color, checkerboard: Boolean = false,
    update: (Float, Boolean) -> Unit,
) {
    Canvas(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(11.dp)).semantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
        setProgress { update(it.coerceIn(0f, 1f), true); true }
    }.colorGesture { x, _, done -> update(x, done) }) {
        val height = 8.dp.toPx()
        val origin = Offset(2.dp.toPx(), (size.height - height) / 2)
        val track = Size((size.width - 2 * origin.x).coerceAtLeast(0f), height)
        if (checkerboard) {
            val cell = height / 2
            drawRect(Color(0xffdddddd), origin, track)
            for (col in 0 until (track.width / cell).toInt()) {
                drawRect(Color(0xff868686), origin + Offset(col * cell, if (col % 2 == 0) 0f else cell),
                    Size(cell, cell))
            }
        }
        drawRoundRect(color, origin, track, CornerRadius(height / 2))
        val radius = 10.dp.toPx()
        val p = Offset(radius + (size.width - radius * 2) * value, center.y)
        drawCircle(thumb, radius, p)
        drawCircle(Color.White, radius - 1.dp.toPx(), p, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun Modifier.colorGesture(update: (Float, Float, Boolean) -> Unit): Modifier {
    val current by rememberUpdatedState(update)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            fun send(p: Offset, done: Boolean) {
                current((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f), done)
            }
            down.consume()
            send(down.position, false)
            var last = down.position
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    last = change.position
                    if (!change.pressed) break
                    send(last, false)
                    change.consume()
                }
            } finally {
                send(last, true)
            }
        }
    }
}
