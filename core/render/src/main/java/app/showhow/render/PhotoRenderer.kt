package app.showhow.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The one drawing routine for edited photos: the editor calls [draw] every frame on
 * its canvas, Apply calls [renderToFile] offscreen. Never draw annotations a second way elsewhere.
 */
class PhotoRenderer(private val typeface: Typeface? = null) {

    /** Size of the shown result for an original of [w]×[h] after crop and rotation. */
    fun outputSize(model: EditModel, w: Int, h: Int): Pair<Int, Int> {
        val cw = (model.crop.width * w).roundToInt().coerceAtLeast(1)
        val ch = (model.crop.height * h).roundToInt().coerceAtLeast(1)
        return if (model.rotation % 2 == 1) ch to cw else cw to ch
    }

    /**
     * Maps original-photo pixels to an output of [outW]×[outH]: crop, then mirror, then rotation.
     * The editor post-concats its own pan/zoom.
     */
    fun photoToOutput(model: EditModel, w: Int, h: Int, outW: Int, outH: Int): Matrix {
        val c = model.crop
        val cw = c.width * w
        val ch = c.height * h
        val rotated = model.rotation % 2 == 1
        return Matrix().apply {
            postTranslate(-c.left * w - cw / 2, -c.top * h - ch / 2) // crop centre to origin
            if (model.mirror) postScale(-1f, 1f)
            postRotate(90f * model.rotation)
            val s = if (rotated) outW / ch else outW / cw
            postScale(s, s)
            postTranslate(outW / 2f, outH / 2f)
        }
    }

    /** Draws [photo] and the model's objects. [photoToCanvas] maps original pixels to canvas pixels. */
    fun draw(canvas: Canvas, photo: Bitmap, model: EditModel, photoToCanvas: Matrix, origW: Int, origH: Int) {
        val save = canvas.save()
        canvas.concat(photoToCanvas)
        // The photo bitmap may be a downsampled preview: stretch it over the original's pixel space.
        canvas.drawBitmap(photo, null, RectF(0f, 0f, origW.toFloat(), origH.toFloat()), bitmapPaint)
        drawObjects(canvas, model, origW, origH)
        canvas.restoreToCount(save)
    }

    private fun drawObjects(canvas: Canvas, model: EditModel, w: Int, h: Int) {
        fun px(p: NPoint) = p.x * w to p.y * h
        val objs = model.objects
        val lastEraser = objs.indexOfLast { it is EditObject.Eraser }
        var index = 0
        while (index < objs.size) {
            when (val o = objs[index]) {
                is EditObject.Pen -> {
                    if (index >= lastEraser) {
                        stroke(canvas, o.points, o.color, o.width * w, w, h, erase = false)
                    } else {
                        // Keep adjacent strokes together. A figure between two runs keeps its place in
                        // the drawing order while a later eraser can still cut either run.
                        val layer = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
                        var end = index
                        while (end < objs.size) {
                            when (val q = objs[end]) {
                                is EditObject.Pen -> stroke(canvas, q.points, q.color, q.width * w, w, h, erase = false)
                                is EditObject.Eraser -> stroke(canvas, q.points, 0, q.width * w, w, h, erase = true)
                                else -> break
                            }
                            end++
                        }
                        for (k in end..lastEraser) {
                            val eraser = objs[k] as? EditObject.Eraser ?: continue
                            stroke(canvas, eraser.points, 0, eraser.width * w, w, h, erase = true)
                        }
                        canvas.restoreToCount(layer)
                        index = end
                        continue
                    }
                }
                is EditObject.Eraser -> {} // Already used by preceding pen runs.
                is EditObject.Arrow -> arrow(canvas, px(o.from), px(o.to), o.color, o.width * w, w * 4f / 1280)
                is EditObject.Rect -> shape(canvas, o.box, o.color, o.width * w, o.filled, w, h, false, o.angleDegrees)
                is EditObject.Ellipse -> shape(canvas, o.box, o.color, o.width * w, o.filled, w, h, true, o.angleDegrees)
                is EditObject.Text -> text(canvas, o, model, w, h)
            }
            index++
        }
    }

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val clear = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private val path = Path()

    private fun stroke(c: Canvas, pts: List<NPoint>, color: Int, width: Float, w: Int, h: Int, erase: Boolean) {
        if (pts.isEmpty()) return
        path.rewind()
        path.moveTo(pts[0].x * w, pts[0].y * h)
        if (pts.size == 1) path.lineTo(pts[0].x * w + 0.01f, pts[0].y * h)
        for (i in 1 until pts.size) {
            // Quadratic smoothing through midpoints, like the prototype's pen.
            val a = pts[i - 1]; val b = pts[i]
            path.quadTo(a.x * w, a.y * h, (a.x + b.x) / 2 * w, (a.y + b.y) / 2 * h)
        }
        path.lineTo(pts.last().x * w, pts.last().y * h)
        line.xfermode = if (erase) clear else null
        line.color = color
        line.strokeWidth = width
        c.drawPath(path, line)
        line.xfermode = null
    }

    private fun arrow(c: Canvas, a: Pair<Float, Float>, b: Pair<Float, Float>, color: Int, width: Float, edge: Float) {
        val ang = atan2(b.second - a.second, b.first - a.first)
        val len = 6.5f * edge + 3.2f * width
        path.rewind()
        path.moveTo(a.first, a.second)
        path.lineTo(b.first, b.second)
        path.moveTo(b.first - cos(ang - 0.5f) * len, b.second - sin(ang - 0.5f) * len)
        path.lineTo(b.first, b.second)
        path.lineTo(b.first - cos(ang + 0.5f) * len, b.second - sin(ang + 0.5f) * len)
        line.color = Color.WHITE
        line.strokeWidth = width + 2 * edge
        val alpha = Color.alpha(color)
        val layer = if (alpha < 255) {
            val bounds = RectF()
            path.computeBounds(bounds, true)
            val padding = width / 2 + edge + 1
            bounds.inset(-padding, -padding)
            c.saveLayerAlpha(bounds, alpha)
        } else c.save()
        c.drawPath(path, line)
        line.color = color or 0xFF000000.toInt()
        line.strokeWidth = width
        c.drawPath(path, line)
        c.restoreToCount(layer)
    }

    private fun shape(
        c: Canvas, r: NRect, color: Int, width: Float, filled: Boolean, w: Int, h: Int, oval: Boolean, angle: Float,
    ) {
        val rect = RectF(r.left * w, r.top * h, r.right * w, r.bottom * h)
        val transform = c.save()
        if (angle != 0f) c.rotate(angle, rect.centerX(), rect.centerY())
        fun draw(paint: Paint) {
            if (oval) c.drawOval(rect, paint) else c.drawRoundRect(rect, width * 1.2f, width * 1.2f, paint)
        }
        val edge = w * 4f / 1280
        val alpha = Color.alpha(color)
        val layer = if (alpha < 255) {
            val padding = width / 2 + edge + 1
            c.saveLayerAlpha(RectF(rect).apply { inset(-padding, -padding) }, alpha)
        } else c.save()
        line.color = Color.WHITE
        line.strokeWidth = if (filled) edge else width + 2 * edge
        if (filled) {
            fill.color = color or 0xFF000000.toInt()
            draw(fill)
            draw(line)
        } else {
            draw(line)
            line.color = color or 0xFF000000.toInt()
            line.strokeWidth = width
            draw(line)
        }
        c.restoreToCount(layer)
        c.restoreToCount(transform)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

    fun labelBounds(o: EditObject.Text, w: Int, h: Int): NRect {
        val box = naturalLabelBounds(o, w, h)
        if (o.rotation % 2 == 0) return box
        val x = (box.left + box.right) / 2
        val y = (box.top + box.bottom) / 2
        val halfWidth = box.height * h / w / 2
        val halfHeight = box.width * w / h / 2
        return NRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
    }

    /** Pins a new label's visible top-left corner to its insertion point in the workspace. */
    fun placeLabel(o: EditObject.Text, model: EditModel, w: Int, h: Int): EditObject.Text {
        val (outputWidth, outputHeight) = outputSize(model, w, h)
        val transform = photoToOutput(model, w, h, outputWidth, outputHeight)
        val bounds = labelBounds(o, w, h)
        val visible = RectF(bounds.left * w, bounds.top * h, bounds.right * w, bounds.bottom * h)
        transform.mapRect(visible)
        val target = floatArrayOf(o.at.x * w, o.at.y * h)
        transform.mapPoints(target)
        val x = target[0].coerceIn(0f, (outputWidth - visible.width()).coerceAtLeast(0f))
        val y = target[1].coerceIn(0f, (outputHeight - visible.height()).coerceAtLeast(0f))
        val delta = floatArrayOf(x - visible.left, y - visible.top)
        val inverse = Matrix()
        if (!transform.invert(inverse)) return o
        inverse.mapVectors(delta)
        return o.copy(at = NPoint(o.at.x + delta[0] / w, o.at.y + delta[1] / h))
    }

    private fun naturalLabelBounds(o: EditObject.Text, w: Int, h: Int): NRect {
        textPaint.typeface = typeface ?: Typeface.DEFAULT_BOLD
        textPaint.textSize = o.size * w
        val lines = o.text.split('\n')
        val pad = textPaint.textSize * .45f
        val width = lines.maxOf { textPaint.measureText(it) } + 2 * pad
        val height = textPaint.textSize * (1.3f * lines.size + .4f)
        return NRect(o.at.x, o.at.y, o.at.x + width / w, o.at.y + height / h)
    }

    /**
     * Labels rotate with the photo, but their letters are never mirrored (§6.1): when the model is
     * mirrored, flip the label back around its own centre.
     */
    private fun text(c: Canvas, o: EditObject.Text, model: EditModel, w: Int, h: Int) {
        val bounds = naturalLabelBounds(o, w, h)
        val lines = o.text.split('\n')
        val lh = textPaint.textSize * 1.3f
        val pad = textPaint.textSize * .45f
        val box = RectF(bounds.left * w, bounds.top * h, bounds.right * w, bounds.bottom * h)
        val s = c.save()
        val angle = o.rotation * 90f + o.angleDegrees
        if (angle != 0f) c.rotate(angle, box.centerX(), box.centerY())
        if (model.mirror) c.scale(-1f, 1f, box.centerX(), box.centerY())
        val alpha = Color.alpha(o.color)
        val layer = if (o.background && alpha < 255) c.saveLayerAlpha(box, alpha) else c.save()
        if (o.background) {
            fill.color = o.color or 0xFF000000.toInt()
            val radius = textPaint.textSize * .35f
            c.drawRoundRect(box, radius, radius, fill)
            textPaint.color = if (Color.luminance(o.color) > 0.179f) Color.BLACK else Color.WHITE
        } else textPaint.color = o.color
        lines.forEachIndexed { i, s1 -> c.drawText(s1, box.left + pad, box.top + textPaint.textSize * 1.08f + i * lh, textPaint) }
        c.restoreToCount(layer)
        c.restoreToCount(s)
    }

    /**
     * Renders the full-size result to [target]. Returns the size written. Runs off the
     * main thread; the original is decoded at full size (≤ 3072 px by the import budget).
     */
    suspend fun renderToFile(
        original: File, model: EditModel, target: File, quality: Int = 85,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
    ): Pair<Int, Int> =
        withContext(Dispatchers.Default) {
            val photo = BitmapFactory.decodeFile(original.path) ?: throw IOException("Cannot decode ${original.name}")
            try {
                writeFrame(photo, model, target, quality, format = format)
            } finally {
                photo.recycle()
            }
        }

    suspend fun saveLastFrame(photo: Bitmap, model: EditModel, target: File): Pair<Int, Int> =
        withContext(Dispatchers.Default) { writeFrame(photo, model, target, quality = 78, maxEdge = 640) }

    private fun writeFrame(
        photo: Bitmap, model: EditModel, target: File, quality: Int, maxEdge: Int = Int.MAX_VALUE,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
    ): Pair<Int, Int> {
        val (w, h) = outputSize(model, photo.width, photo.height)
        val scale = (maxEdge.toFloat() / maxOf(w, h)).coerceAtMost(1f)
        val ow = (w * scale).roundToInt().coerceAtLeast(1)
        val oh = (h * scale).roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
        try {
            draw(Canvas(out), photo, model, photoToOutput(model, photo.width, photo.height, ow, oh), photo.width, photo.height)
            val part = File(target.path + ".part")
            FileOutputStream(part).use { s ->
                if (!out.compress(format, quality, s)) throw IOException("Image encoding failed")
                s.fd.sync()
            }
            if (!part.renameTo(target)) throw IOException("Could not move the rendered image into place")
            return ow to oh
        } finally {
            out.recycle()
        }
    }
}
