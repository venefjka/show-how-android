package app.showhow.feature.photoeditor

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.render.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal class PhotoProjection(
    renderer: PhotoRenderer,
    model: EditModel,
    val width: Int,
    val height: Int,
    size: IntSize,
    zoom: Float = 1f,
    pan: Offset = Offset.Zero,
) {
    private val dimensions = renderer.outputSize(model, width, height)
    private val fit = minOf(size.width.toFloat() / dimensions.first, size.height.toFloat() / dimensions.second)
    private val w = (dimensions.first * fit).roundToInt().coerceAtLeast(1)
    private val h = (dimensions.second * fit).roundToInt().coerceAtLeast(1)
    private val center = Offset(size.width / 2f, size.height / 2f) + pan
    // The renderer scales both axes from output width. Use that same scale for the frame.
    private val sourceWidth = model.crop.width * width
    private val sourceHeight = model.crop.height * height
    private val aspect = if (model.rotation % 2 == 0) sourceHeight / sourceWidth else sourceWidth / sourceHeight
    private val frameHeight = w * zoom * aspect
    val scale = w * zoom / dimensions.first
    val frame = Rect(center.x - w * zoom / 2, center.y - frameHeight / 2,
        center.x + w * zoom / 2, center.y + frameHeight / 2)
    val matrix = renderer.photoToOutput(model, width, height, w, h).apply {
        postScale(zoom, zoom)
        postTranslate(frame.left, center.y - h * zoom / 2)
    }
    private val inverse = Matrix().also { matrix.invert(it) }

    fun original(p: Offset): NPoint {
        val coords = floatArrayOf(p.x, p.y)
        inverse.mapPoints(coords)
        return NPoint(coords[0] / width, coords[1] / height)
    }

    fun screen(p: NPoint): Offset {
        val coords = floatArrayOf(p.x * width, p.y * height)
        matrix.mapPoints(coords)
        return Offset(coords[0], coords[1])
    }

    fun crop(rect: Rect): NRect = box(original(rect.topLeft), original(rect.bottomRight))
    fun screen(rect: NRect): Rect {
        val first = screen(NPoint(rect.left, rect.top))
        val last = screen(NPoint(rect.right, rect.bottom))
        return Rect(minOf(first.x, last.x), minOf(first.y, last.y),
            maxOf(first.x, last.x), maxOf(first.y, last.y))
    }
}

internal fun NRect.withinPhoto(keepRatio: Boolean = false): NRect {
    val factor = if (keepRatio) minOf(1f, 1f / maxOf(width, height)) else 1f
    val boundedWidth = (width * factor).coerceIn(.005f, 1f)
    val boundedHeight = (height * factor).coerceIn(.005f, 1f)
    val x = left.coerceIn(0f, 1f - boundedWidth)
    val y = top.coerceIn(0f, 1f - boundedHeight)
    return NRect(x, y, x + boundedWidth, y + boundedHeight)
}

internal fun ratioCrop(model: EditModel, ratio: Float, w: Int, h: Int): NRect {
    val originalRatio = if (model.rotation % 2 == 0) ratio else 1 / ratio
    val normalized = originalRatio * h / w
    val crop = model.crop
    val width = minOf(crop.width, crop.height * normalized)
    val height = width / normalized
    val left = (crop.left + crop.right - width) / 2
    val top = (crop.top + crop.bottom - height) / 2
    return NRect(left, top, left + width, top + height)
}

private fun EditObject.bounds(renderer: PhotoRenderer, w: Int, h: Int): NRect = when (this) {
    is EditObject.Rect -> box
    is EditObject.Ellipse -> box
    is EditObject.Arrow -> box(from, to)
    is EditObject.Pen -> if (points.isEmpty()) NRect.Full else
        NRect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    is EditObject.Eraser -> NRect.Full
    is EditObject.Text -> renderer.labelBounds(this, w, h)
}

private fun EditObject.handles(): List<NPoint> {
    val box = when (this) {
        is EditObject.Arrow -> return listOf(from, to)
        is EditObject.Ellipse -> box
        is EditObject.Rect -> box
        else -> return emptyList()
    }
    return listOf(NPoint(box.left, box.top), NPoint(box.right, box.top),
        NPoint(box.left, box.bottom), NPoint(box.right, box.bottom))
}

private fun NPoint.clamped() = NPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))

private fun NRect.corners() = listOf(
    NPoint(left, top), NPoint(right, top), NPoint(right, bottom), NPoint(left, bottom),
)

private fun List<Offset>.envelope() = Rect(minOf { it.x }, minOf { it.y }, maxOf { it.x }, maxOf { it.y })

private fun photoAngle(point: NPoint, center: NPoint, w: Int, h: Int) =
    Math.toDegrees(atan2((point.y - center.y) * h, (point.x - center.x) * w).toDouble()).toFloat()

private fun rotationGrip(bounds: Rect, size: IntSize, inset: Float, gap: Float): Offset {
    val right = bounds.right + gap < size.width - inset || bounds.left - gap < inset
    val bottom = bounds.bottom + gap < size.height - inset || bounds.top - gap < inset
    val corner = Offset(if (right) bounds.right else bounds.left, if (bottom) bounds.bottom else bounds.top)
    val x = (corner.x + if (right) gap else -gap).coerceIn(inset, (size.width - inset).coerceAtLeast(inset))
    val y = (corner.y + if (bottom) gap else -gap).coerceIn(inset, (size.height - inset).coerceAtLeast(inset))
    return Offset(x, y)
}

@Composable
internal fun EditorCanvas(
    bitmap: Bitmap,
    session: EditSession,
    renderer: PhotoRenderer,
    modifier: Modifier,
    onText: (NPoint) -> Unit,
    onBackdrop: @Composable (IntSize, (Offset) -> Color) -> Unit,
    onSelection: @Composable (Rect, IntSize) -> Unit,
) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(session.panel == Panel.Crop, session.model.crop, session.model.rotation) { mutableFloatStateOf(1f) }
    var pan by remember(session.panel == Panel.Crop, session.model.crop, session.model.rotation) { mutableStateOf(Offset.Zero) }
    var cropPreview by remember { mutableStateOf<Rect?>(null) }
    var cropMatrix by remember { mutableStateOf<Matrix?>(null) }
    val cropFade = remember { Animatable(0f) }
    val adjusting = cropPreview != null
    LaunchedEffect(adjusting, session.panel) {
        when {
            session.panel != Panel.Crop -> cropFade.snapTo(0f)
            adjusting -> cropFade.animateTo(1f, tween(160))
            cropFade.value > 0f -> {
                delay(150)
                cropFade.animateTo(0f, tween(700))
            }
        }
    }
    val animationScope = rememberCoroutineScope()
    var settle by remember { mutableStateOf<Job?>(null) }
    val current = session.current
    val inset = if (session.panel == Panel.Crop) with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.roundToPx() } else 0
    val fittedViewport = IntSize((viewport.width - 2 * inset).coerceAtLeast(1), (viewport.height - 2 * inset).coerceAtLeast(1))
    val projection = PhotoProjection(renderer, current, bitmap.width, bitmap.height, fittedViewport,
        zoom, pan + Offset(inset.toFloat(), inset.toFloat()))
    val latest by rememberUpdatedState(projection)
    var rotationFeedback by remember { mutableStateOf<Int?>(null) }
    val gripInsets = with(LocalDensity.current) { 24.dp.toPx() }
    val gripGap = with(LocalDensity.current) { 30.dp.toPx() }
    fun EditObject.screenCorners(transform: PhotoProjection, padding: Float = 0f): List<Offset> {
        val bounds = bounds(renderer, bitmap.width, bitmap.height)
        val dx = padding / (transform.scale * bitmap.width)
        val dy = padding / (transform.scale * bitmap.height)
        val outline = NRect(bounds.left - dx, bounds.top - dy, bounds.right + dx, bounds.bottom + dy)
        return outline.corners().map { transform.screen(it.rotatedAround(bounds.center, angleDegrees, bitmap.width, bitmap.height)) }
    }
    var loupe by remember(session.panel) { mutableStateOf<Offset?>(null) }
    fun sample(p: Offset, transform: PhotoProjection): Int {
        val original = transform.original(p)
        return bitmap.getPixel((original.x * bitmap.width).toInt().coerceIn(0, bitmap.width - 1),
            (original.y * bitmap.height).toInt().coerceIn(0, bitmap.height - 1))
    }

    val interactive = session.panel == Panel.Tools || session.panel == Panel.Shapes
    val availableMarks = current.objects.filterNot { it is EditObject.Eraser }
    Canvas(modifier.onSizeChanged { viewport = it }.semantics {
        contentDescription = "Рабочая область фото"
        val selected = session.selected
        if (selected != null) stateDescription = "Пометка выбрана"
        if (interactive) {
            customActions = buildList {
                if (availableMarks.isNotEmpty()) add(CustomAccessibilityAction("Выбрать следующую пометку") {
                    val index = availableMarks.indexOfFirst { it.id == selected?.id }
                    session.select(availableMarks[(index + 1) % availableMarks.size])
                    true
                })
                if (session.tool == Tool.Text) add(CustomAccessibilityAction("Добавить подпись") {
                    onText(projection.original(projection.frame.center).clamped())
                    true
                })
                if (selected != null) {
                    for ((name, step) in listOf("Повернуть влево" to -15f, "Повернуть вправо" to 15f)) {
                        add(CustomAccessibilityAction(name) {
                            val center = selected.bounds(renderer, bitmap.width, bitmap.height).center
                            val angle = if (current.mirror) -step else step
                            session.turnMark(selected, center, angle, bitmap.width, bitmap.height)
                            session.finishGesture(true)
                            true
                        })
                    }
                    val directions = listOf("Влево" to (-.02f to 0f), "Вправо" to (.02f to 0f),
                        "Вверх" to (0f to -.02f), "Вниз" to (0f to .02f))
                    for ((name, delta) in directions) add(CustomAccessibilityAction("Сдвинуть пометку · $name") {
                        val center = projection.frame.center
                        val from = projection.original(center)
                        val to = projection.original(center + Offset(projection.frame.width * delta.first,
                            projection.frame.height * delta.second))
                        session.move(selected, to.x - from.x, to.y - from.y)
                        session.finishGesture(true)
                        true
                    })
                }
            }
        }
    }
        .pointerInput(session, session.panel, bitmap, viewport) {
            awaitEachGesture {
                val down = awaitFirstDown()
                settle?.cancel()
                val base = latest
                val startZoom = zoom
                val photoBounds = base.frame.intersect(Rect(0f, 0f, size.width.toFloat(), size.height.toFloat()))
                val initial = session.current
                val panel = session.panel
                val start = down.position
                if (panel == Panel.Color) return@awaitEachGesture
                val selected = session.selected.takeIf { panel != Panel.Crop && panel != Panel.Eyedropper }
                val selectedBounds = selected?.bounds(renderer, bitmap.width, bitmap.height)
                val handles = selected?.handles().orEmpty()
                val handlePositions = if (selected == null || selectedBounds == null) emptyList() else
                    handles.map { base.screen(it.rotatedAround(
                        selectedBounds.center, selected.angleDegrees, bitmap.width, bitmap.height,
                    )) }
                val resizeIndex = handlePositions.indices.minByOrNull { (handlePositions[it] - start).getDistance() }
                    ?.takeIf { (handlePositions[it] - start).getDistance() < 24.dp.toPx() }
                val grip = selected?.let { rotationGrip(it.screenCorners(base).envelope(), viewport, gripInsets, gripGap) }
                val gripDistance = grip?.let { (it - start).getDistance() } ?: Float.MAX_VALUE
                val turning = gripDistance < gripInsets &&
                    (resizeIndex == null || gripDistance < (handlePositions[resizeIndex] - start).getDistance())
                if (!base.frame.contains(start) && panel != Panel.Crop && !turning && resizeIndex == null) return@awaitEachGesture
                down.consume()
                val startPoint = base.original(start).clamped()
                val hit = HitTest.find(initial, startPoint.x * bitmap.width, startPoint.y * bitmap.height,
                    bitmap.width, bitmap.height, 12.dp.toPx() / base.scale) {
                    val bounds = renderer.labelBounds(it, bitmap.width, bitmap.height)
                    if (it.rotation % 2 == 0) bounds.width * bitmap.width else bounds.height * bitmap.height
                }
                val moveMark = hit?.takeIf { it.id == session.selectedId }
                val rotationCenter = selectedBounds?.center
                val startAngle = if (turning && rotationCenter != null) {
                    photoAngle(base.original(start), rotationCenter, bitmap.width, bitmap.height)
                } else 0f
                val handle = 24.dp.toPx()
                val edgeX = when {
                    abs(start.x - base.frame.left) <= handle -> -1
                    abs(start.x - base.frame.right) <= handle -> 1
                    else -> 0
                }
                val edgeY = when {
                    abs(start.y - base.frame.top) <= handle -> -1
                    abs(start.y - base.frame.bottom) <= handle -> 1
                    else -> 0
                }
                val resizing = panel == Panel.Crop && (
                    edgeX != 0 && (edgeY != 0 || abs(start.y - base.frame.center.y) <= handle) ||
                    edgeY != 0 && abs(start.x - base.frame.center.x) <= handle
                )
                if (panel == Panel.Crop && !resizing && !base.frame.contains(start)) return@awaitEachGesture
                val points = mutableListOf(startPoint)
                var dragged = false
                var multi = false
                var released = false
                var tapped = false
                var ring = loupe ?: base.frame.center
                var crop = base.frame
                val originalPhoto = base.screen(NRect.Full)
                var cropPhoto = originalPhoto
                var translatingPhoto = false
                val maxPhotoWidth = 8f * minOf(fittedViewport.width.toFloat(),
                    fittedViewport.height * originalPhoto.width / originalPhoto.height)
                try {
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) {
                            released = true
                            tapped = change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                            break
                        }
                        if (event.changes.any { it.isConsumed }) break
                        val delta = change.position - start
                        dragged = dragged || delta.getDistance() >= viewConfiguration.touchSlop
                        if (panel == Panel.Eyedropper) {
                            ring += change.position - change.previousPosition
                            ring = Offset(ring.x.coerceIn(photoBounds.left, photoBounds.right),
                                ring.y.coerceIn(photoBounds.top, photoBounds.bottom))
                            loupe = ring
                        } else if (panel == Panel.Crop && (dragged || pressed > 1 || translatingPhoto)) {
                            val ratio = session.cropRatio
                            val minimum = 28.dp.toPx().coerceAtMost(minOf(base.frame.width, base.frame.height))
                            if (resizing && !translatingPhoto && pressed == 1) {
                                var left = if (edgeX < 0) (base.frame.left + delta.x).coerceAtMost(base.frame.right - minimum) else base.frame.left
                                var right = if (edgeX > 0) (base.frame.right + delta.x).coerceAtLeast(left + minimum) else base.frame.right
                                var top = if (edgeY < 0) (base.frame.top + delta.y).coerceAtMost(base.frame.bottom - minimum) else base.frame.top
                                var bottom = if (edgeY > 0) (base.frame.bottom + delta.y).coerceAtLeast(top + minimum) else base.frame.bottom
                                if (ratio != null) {
                                    if (edgeX != 0) {
                                        val h = (right - left) / ratio
                                        if (edgeY < 0) top = bottom - h else if (edgeY > 0) bottom = top + h
                                        else { top = base.frame.center.y - h / 2; bottom = top + h }
                                    } else {
                                        val w = (bottom - top) * ratio
                                        left = base.frame.center.x - w / 2
                                        right = left + w
                                    }
                                }
                                crop = Rect(left, top, right, bottom)
                                crop = base.screen(base.crop(crop).withinPhoto(keepRatio = ratio != null))
                                cropMatrix = base.matrix
                            } else {
                                val movement = if (!translatingPhoto && pressed == 1) delta else event.calculatePan()
                                val anchor = if (pressed > 1) {
                                    event.calculateCentroid(useCurrent = false).takeIf { it.isSpecified } ?: crop.center
                                } else change.previousPosition
                                cropPhoto = transformCropPhoto(
                                    cropPhoto, crop, anchor, movement, event.calculateZoom(), maxPhotoWidth,
                                )
                                translatingPhoto = true
                                val factor = cropPhoto.width / originalPhoto.width
                                val origin = cropPhoto.topLeft - originalPhoto.topLeft * factor
                                cropMatrix = Matrix(base.matrix).apply {
                                    postScale(factor, factor)
                                    postTranslate(origin.x, origin.y)
                                }
                            }
                            cropPreview = crop
                        } else if (pressed > 1) {
                            if (!multi) {
                                session.finishGesture(false)
                                rotationFeedback = null
                            }
                            multi = true
                            val next = (zoom * event.calculateZoom()).coerceIn(1f, 8f)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val anchor = event.calculateCentroid() - center
                            pan = if (next == 1f) Offset.Zero else
                                (pan - anchor) * (next / zoom) + anchor + event.calculatePan()
                            val limitX = (base.frame.width / startZoom * (next - 1f)) / 2
                            val limitY = (base.frame.height / startZoom * (next - 1f)) / 2
                            pan = Offset(pan.x.coerceIn(-limitX, limitX), pan.y.coerceIn(-limitY, limitY))
                            zoom = next
                        } else if (dragged && !multi) {
                            val p = base.original(change.position).clamped()
                            if (turning && selected != null && rotationCenter != null) {
                                if ((change.position - base.screen(rotationCenter)).getDistance() > 8.dp.toPx()) {
                                    val angle = photoAngle(base.original(change.position), rotationCenter, bitmap.width, bitmap.height)
                                    val delta = (angle - startAngle + 540f) % 360f - 180f
                                    session.turnMark(selected, rotationCenter, delta, bitmap.width, bitmap.height)
                                    rotationFeedback = (if (initial.mirror) -delta else delta).roundToInt()
                                }
                            } else if (selected != null && resizeIndex != null) {
                                val anchor = handles[handles.lastIndex - resizeIndex]
                                session.resizeMark(selected, anchor, p, resizeIndex, bitmap.width, bitmap.height)
                            } else if (moveMark != null) {
                                val bounds = moveMark.bounds(renderer, bitmap.width, bitmap.height)
                                val dx = (p.x - startPoint.x).coerceIn(minOf(0f, -bounds.left), maxOf(0f, 1f - bounds.right))
                                val dy = (p.y - startPoint.y).coerceIn(minOf(0f, -bounds.top), maxOf(0f, 1f - bounds.bottom))
                                session.move(moveMark, dx, dy)
                            }
                            else if (session.tool != Tool.Text) {
                                session.select(null)
                                points += p
                                session.draw(points.toList())
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } while (true)
                } finally {
                    rotationFeedback = null
                    when {
                        panel == Panel.Crop -> {
                            if (released && cropPreview != null) {
                                val source = cropInStartingProjection(crop, originalPhoto, cropPhoto)
                                val model = initial.copy(crop = base.crop(source).withinPhoto(keepRatio = true))
                                session.geometry(model)
                                val fittedProjection = PhotoProjection(renderer, model, bitmap.width, bitmap.height, fittedViewport,
                                    pan = Offset(inset.toFloat(), inset.toFloat()))
                                val fitted = fittedProjection.frame
                                val startScale = (crop.width / fitted.width).coerceAtLeast(.005f)
                                val startPan = crop.center - fitted.center
                                zoom = startScale
                                pan = startPan
                                if (!translatingPhoto) settle = animationScope.launch {
                                    val targetScale = (maxPhotoWidth / fittedProjection.screen(NRect.Full).width).coerceAtMost(1f)
                                    Animatable(0f).animateTo(1f, tween(320, easing = FastOutSlowInEasing)) {
                                        zoom = startScale + (targetScale - startScale) * value
                                        pan = startPan * (1f - value)
                                    }
                                }
                            }
                            cropPreview = null
                            cropMatrix = null
                        }
                        panel == Panel.Eyedropper -> if (released && dragged) {
                            session.recolor(sample(ring, base), true)
                            session.panel = Panel.Tools
                        }
                        !released || multi -> session.finishGesture(false)
                        dragged && (turning || moveMark != null || resizeIndex != null) -> session.finishGesture(true)
                        turning || resizeIndex != null -> Unit
                        dragged && session.tool != Tool.Text -> session.completeDrawing(bitmap.width, bitmap.height)
                        tapped && session.tool == Tool.Eraser -> {
                            session.draw(listOf(startPoint))
                            session.completeDrawing(bitmap.width, bitmap.height)
                        }
                        tapped && !dragged && hit != null -> session.select(hit)
                        tapped && !dragged && session.tool == Tool.Text -> onText(startPoint)
                        tapped && !dragged -> session.select(null)
                    }
                }
            }
        }) {
        val matrix = cropMatrix ?: projection.matrix
        val frame = cropPreview ?: projection.frame
        fun drawPhoto() = drawIntoCanvas {
            renderer.draw(it.nativeCanvas, bitmap, current, matrix, bitmap.width, bitmap.height)
        }
        val overlay = cropFade.value
        if (session.panel == Panel.Crop && overlay > 0f) {
            drawIntoCanvas {
                val native = it.nativeCanvas
                val layer = native.saveLayerAlpha(null, (overlay * 255).roundToInt())
                renderer.draw(native, bitmap, current, matrix, bitmap.width, bitmap.height)
                native.drawColor(android.graphics.Color.argb(148, 0, 0, 0))
                native.restoreToCount(layer)
            }
        }
        clipRect(frame.left, frame.top, frame.right, frame.bottom) { drawPhoto() }
        if (session.panel == Panel.Crop) {
            val white = Color.White
            drawRect(white, frame.topLeft, frame.size, style = Stroke(1.dp.toPx()))
            if (overlay > 0f) for (i in 1..2) {
                val x = frame.left + frame.width * i / 3
                val y = frame.top + frame.height * i / 3
                drawLine(white.copy(alpha = .45f * overlay), Offset(x, frame.top), Offset(x, frame.bottom))
                drawLine(white.copy(alpha = .45f * overlay), Offset(frame.left, y), Offset(frame.right, y))
            }
            val arm = 20.dp.toPx()
            val thickness = 4.dp.toPx()
            val corners = listOf(frame.topLeft, frame.topRight, frame.bottomLeft, frame.bottomRight)
            corners.forEachIndexed { index, p ->
                drawLine(white, p, p + Offset(if (index % 2 == 0) arm else -arm, 0f), thickness)
                drawLine(white, p, p + Offset(0f, if (index < 2) arm else -arm), thickness)
            }
            val half = 12.dp.toPx()
            for (y in listOf(frame.top, frame.bottom)) drawLine(white, Offset(frame.center.x - half, y), Offset(frame.center.x + half, y), thickness)
            for (x in listOf(frame.left, frame.right)) drawLine(white, Offset(x, frame.center.y - half), Offset(x, frame.center.y + half), thickness)
        }
        if (session.panel == Panel.Eyedropper) {
            val center = loupe ?: projection.frame.center
            drawCircle(Color.White, 38.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color(sample(center, projection)), 31.dp.toPx(), center, style = Stroke(12.dp.toPx()))
            drawCircle(Color.White, 24.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White, 3.dp.toPx(), center)
        }
        if (session.panel == Panel.Tools || session.panel == Panel.Shapes) session.selected?.let {
            val bounds = it.bounds(renderer, bitmap.width, bitmap.height)
            if (it !is EditObject.Arrow) {
                val corners = it.screenCorners(projection, 10.dp.toPx())
                val outline = Path().apply {
                    moveTo(corners[0].x, corners[0].y)
                    for (corner in corners.drop(1)) lineTo(corner.x, corner.y)
                    close()
                }
                drawPath(outline, Color.White, style = Stroke(1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
            }
            it.handles().forEach { point ->
                val center = projection.screen(point.rotatedAround(bounds.center, it.angleDegrees, bitmap.width, bitmap.height))
                drawCircle(Color.White, 11.dp.toPx(), center)
                drawCircle(Color(0xFF151515), 11.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
            }
        }
    }
    if (session.panel == Panel.Tools || session.panel == Panel.Shapes) session.selected?.let {
        val bounds = it.screenCorners(projection).envelope()
        val grip = rotationGrip(bounds, viewport, gripInsets, gripGap)
        if (rotationFeedback == null) onSelection(bounds, viewport)
        // The canvas owns the rotation gesture. This overlay only supplies the button's appearance.
        Box(
            Modifier.offset {
                IntOffset((grip.x - 20.dp.toPx()).roundToInt(), (grip.y - 20.dp.toPx()).roundToInt())
            }.size(40.dp).stagePill(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ShIcons.RotateRight, contentDescription = null, tint = StageColors.iconOnStage, size = 20.dp)
        }
        rotationFeedback?.let { angle ->
            Text(
                "${angle}°",
                Modifier.offset {
                    IntOffset(
                        (grip.x - 25.dp.toPx()).coerceIn(0f, (viewport.width - 58.dp.toPx()).coerceAtLeast(0f)).roundToInt(),
                        (grip.y - 54.dp.toPx()).coerceAtLeast(0f).roundToInt(),
                    )
                }.background(StageColors.bgStageControl, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                color = StageColors.textOnStage,
                style = ShowHow.type.labelMedium,
            )
        }
    }
    onBackdrop(viewport) { point ->
        if (projection.frame.contains(point)) Color(sample(point, projection)) else Color.Black
    }
}
