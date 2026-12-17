package app.showhow.feature.photoeditor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.showhow.render.EditModel
import app.showhow.render.EditObject
import app.showhow.render.NPoint
import app.showhow.render.NRect
import app.showhow.render.resolveErasures
import app.showhow.render.angleDegrees
import app.showhow.render.center
import app.showhow.render.rotatedAround
import app.showhow.render.turned

internal enum class Tool { Pen, Eraser, Arrow, Rectangle, Ellipse, Text }
internal enum class Panel { Tools, Shapes, Crop, Color, Eyedropper }

internal class EditSession(
    val initial: EditModel,
    accent: Int,
) {
    private val undo = ArrayDeque<EditModel>()
    private val redo = ArrayDeque<EditModel>()
    private var nextId = (initial.objects.maxOfOrNull { it.id } ?: 0) + 1
    var model by mutableStateOf(initial)
        private set
    var draft by mutableStateOf<EditModel?>(null)
        private set
    var tool by mutableStateOf(Tool.Pen)
    var panel by mutableStateOf(Panel.Tools)
    var color by mutableStateOf(accent)
        private set
    var selectedId by mutableStateOf<Long?>(null)
        private set
    var cropRatio by mutableStateOf<Float?>(null)
        private set
    var sizeIndex by mutableStateOf(1)
        private set
    val current get() = draft ?: model
    val selected get() = current.objects.firstOrNull { it.id == selectedId }
    val dirty get() = model != initial
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    fun commit(value: EditModel) {
        draft = null
        if (value == model) return
        undo.addLast(model)
        redo.clear()
        model = value
        nextId = maxOf(nextId, (value.objects.maxOfOrNull { it.id } ?: 0) + 1)
        refreshHistory()
    }

    private fun refreshHistory() {
        canUndo = undo.isNotEmpty()
        canRedo = redo.isNotEmpty()
        if (selected == null) selectedId = null
    }

    fun undo() {
        val previous = undo.removeLastOrNull() ?: return
        redo.addLast(model)
        model = previous
        selectedId = null
        refreshHistory()
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(model)
        model = next
        selectedId = null
        refreshHistory()
    }

    fun reset() {
        select(null)
        commit(EditModel())
    }

    fun select(mark: EditObject?) {
        selectedId = mark?.id
        if (mark == null) return
        tool = when (mark) {
            is EditObject.Pen -> Tool.Pen
            is EditObject.Eraser -> Tool.Eraser
            is EditObject.Arrow -> Tool.Arrow
            is EditObject.Rect -> Tool.Rectangle
            is EditObject.Ellipse -> Tool.Ellipse
            is EditObject.Text -> Tool.Text
        }
        color = when (mark) {
            is EditObject.Pen -> mark.color
            is EditObject.Arrow -> mark.color
            is EditObject.Rect -> mark.color
            is EditObject.Ellipse -> mark.color
            is EditObject.Text -> mark.color
            is EditObject.Eraser -> color
        }
    }

    fun use(tool: Tool) {
        if (this.tool != tool) select(null)
        this.tool = tool
    }

    fun recolor(argb: Int, finish: Boolean) {
        color = argb
        val changed = when (val mark = selected) {
            is EditObject.Pen -> mark.copy(color = argb)
            is EditObject.Arrow -> mark.copy(color = argb)
            is EditObject.Rect -> mark.copy(color = argb)
            is EditObject.Ellipse -> mark.copy(color = argb)
            is EditObject.Text -> mark.copy(color = argb)
            else -> null
        }
        if (changed != null) {
            val value = model.replacing(changed)
            if (finish) commit(value) else draft = value
        }
    }

    fun finishColor() {
        val value = draft
        if (value != null) commit(value)
    }

    fun resize(index: Int, finish: Boolean) {
        sizeIndex = index
        val width = strokeWidth()
        val changed = when (val mark = selected) {
            is EditObject.Pen -> mark.copy(width = width)
            is EditObject.Arrow -> mark.copy(width = width)
            is EditObject.Rect -> mark.copy(width = width)
            is EditObject.Ellipse -> mark.copy(width = width)
            is EditObject.Text -> mark.copy(size = textSize())
            else -> null
        }
        if (changed != null) {
            val value = model.replacing(changed)
            if (finish) commit(value) else draft = value
        }
    }

    fun toggleBackground() {
        val changed = when (val mark = selected) {
            is EditObject.Rect -> mark.copy(filled = !mark.filled)
            is EditObject.Ellipse -> mark.copy(filled = !mark.filled)
            is EditObject.Text -> mark.copy(background = !mark.background)
            else -> return
        }
        commit(model.replacing(changed))
    }

    fun deleteSelection() {
        commit(model.copy(objects = model.objects.filterNot { it.id == selectedId }))
    }

    fun enterCrop() {
        select(null)
        draft = model
        cropRatio = null
        panel = Panel.Crop
    }

    fun finishCrop(apply: Boolean) {
        val value = draft
        if (apply && value != null) commit(value) else draft = null
        panel = Panel.Tools
    }

    fun geometry(value: EditModel) {
        draft = value
    }

    fun ratio(value: Float) {
        cropRatio = value.takeUnless { cropRatio == it }
    }

    fun finishGesture(apply: Boolean, selectMark: Boolean = false) {
        val value = draft
        if (apply && value != null) {
            val newMark = value.objects.lastOrNull()?.takeUnless { it is EditObject.Pen || it is EditObject.Eraser }
            commit(value)
            if (selectMark) select(newMark)
        } else {
            draft = null
        }
    }

    fun draw(points: List<NPoint>) {
        val first = points.first()
        val last = points.last()
        val width = strokeWidth()
        val mark = when (tool) {
            Tool.Pen -> EditObject.Pen(nextId, points, color, width)
            Tool.Eraser -> EditObject.Eraser(nextId, points, width)
            Tool.Arrow -> EditObject.Arrow(nextId, first, last, color, width)
            Tool.Rectangle -> EditObject.Rect(nextId, box(first, last), color, width)
            Tool.Ellipse -> EditObject.Ellipse(nextId, box(first, last), color, width)
            Tool.Text -> return
        }
        draft = model.copy(objects = model.objects + mark)
    }

    fun completeDrawing(photoWidth: Int, photoHeight: Int) {
        if (tool == Tool.Eraser) {
            draft?.let { commit(it.resolveErasures(photoWidth, photoHeight)) }
            return
        }
        finishGesture(apply = true, selectMark = tool in setOf(Tool.Arrow, Tool.Rectangle, Tool.Ellipse))
    }

    fun move(mark: EditObject, dx: Float, dy: Float) {
        fun NPoint.moved() = NPoint(x + dx, y + dy)
        fun NRect.moved() = NRect(left + dx, top + dy, right + dx, bottom + dy)
        val moved = when (mark) {
            is EditObject.Pen -> mark.copy(points = mark.points.map { it.moved() })
            is EditObject.Eraser -> return
            is EditObject.Arrow -> mark.copy(from = mark.from.moved(), to = mark.to.moved())
            is EditObject.Rect -> mark.copy(box = mark.box.moved())
            is EditObject.Ellipse -> mark.copy(box = mark.box.moved())
            is EditObject.Text -> mark.copy(at = mark.at.moved())
        }
        draft = model.replacing(moved)
    }

    fun turnMark(mark: EditObject, center: NPoint, degrees: Float, width: Int, height: Int) {
        draft = model.replacing(mark.turned(center, degrees, width, height))
    }

    fun resizeMark(mark: EditObject, anchor: NPoint, point: NPoint, handle: Int, width: Int, height: Int) {
        fun resize(original: NRect): NRect {
            val angle = mark.angleDegrees
            val local = point.rotatedAround(original.center, -angle, width, height)
            val resized = box(anchor, local)
            val fixed = anchor.rotatedAround(original.center, angle, width, height)
            val moved = anchor.rotatedAround(resized.center, angle, width, height)
            val dx = fixed.x - moved.x
            val dy = fixed.y - moved.y
            return NRect(resized.left + dx, resized.top + dy, resized.right + dx, resized.bottom + dy)
        }
        val moved = when (mark) {
            is EditObject.Arrow -> if (handle == 0) mark.copy(from = point) else mark.copy(to = point)
            is EditObject.Rect -> mark.copy(box = resize(mark.box))
            is EditObject.Ellipse -> mark.copy(box = resize(mark.box))
            else -> return
        }
        draft = model.replacing(moved)
    }

    fun saveText(
        label: EditObject.Text?, at: NPoint, text: String,
        place: (EditObject.Text) -> EditObject.Text = { it },
    ) {
        if (text.isBlank()) return
        // The input is horizontal in the workspace. Store its orientation in original-photo space.
        val turns = if (model.mirror) model.rotation else (4 - model.rotation) % 4
        val mark = label?.copy(text = text) ?: EditObject.Text(
            nextId++, at, text, color, textSize(), background = true, rotation = turns,
        ).let(place)
        val value = if (label == null) model.copy(objects = model.objects + mark) else model.replacing(mark)
        commit(value)
        select(mark)
    }

    private fun strokeWidth(): Float = when (tool) {
        Tool.Eraser -> floatArrayOf(12f, 24f, 40f, 56f, 80f)[sizeIndex]
        Tool.Arrow, Tool.Rectangle, Tool.Ellipse -> floatArrayOf(7f, 12f, 20f)[sizeIndex.coerceAtMost(2)]
        else -> floatArrayOf(7f, 12f, 20f, 28f, 40f)[sizeIndex]
    } / 1280f

    private fun textSize() = floatArrayOf(32f, 44f, 58f, 76f, 96f)[sizeIndex] / 1280f

    private fun EditModel.replacing(mark: EditObject) = copy(
        objects = objects.map { if (it.id == mark.id) mark else it },
    )
}

internal fun box(a: NPoint, b: NPoint) = NRect(
    minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y),
)
