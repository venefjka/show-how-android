package app.showhow.render

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Which object is under a tap, in original-photo pixels (§6.2: every mark stays selectable after
 * reopening). Topmost first; [slop] is the touch tolerance in the same pixels. Erasers are not selectable.
 */
object HitTest {
    fun find(model: EditModel, x: Float, y: Float, w: Int, h: Int, slop: Float, textWidth: (EditObject.Text) -> Float): EditObject? {
        var erased = false
        return model.objects.asReversed().firstOrNull { o ->
            when (o) {
                is EditObject.Pen -> !erased && nearPolyline(o.points, x, y, w, h, o.width * w / 2 + slop)
                is EditObject.Arrow -> nearPolyline(listOf(o.from, o.to), x, y, w, h, o.width * w / 2 + slop)
                is EditObject.Rect -> inBox(o.box, x, y, w, h, slop, o.angleDegrees)
                is EditObject.Ellipse -> inBox(o.box, x, y, w, h, slop, o.angleDegrees)
                is EditObject.Text -> {
                    val width = textWidth(o)
                    val height = o.size * w * (1.3f * o.text.lines().size + .4f)
                    val box = NRect(o.at.x, o.at.y, o.at.x + width / w, o.at.y + height / h)
                    inBox(box, x, y, w, h, slop, o.rotation * 90f + o.angleDegrees)
                }
                is EditObject.Eraser -> {
                    erased = erased || nearPolyline(o.points, x, y, w, h, o.width * w / 2)
                    false
                }
            }
        }
    }

    private fun inBox(r: NRect, x: Float, y: Float, w: Int, h: Int, slop: Float, angle: Float): Boolean {
        val local = NPoint(x / w, y / h).rotatedAround(r.center, -angle, w, h)
        return local.x in (r.left - slop / w)..(r.right + slop / w) &&
            local.y in (r.top - slop / h)..(r.bottom + slop / h)
    }

    private fun nearPolyline(pts: List<NPoint>, x: Float, y: Float, w: Int, h: Int, tol: Float): Boolean {
        if (pts.size == 1) return hypot(pts[0].x * w - x, pts[0].y * h - y) <= tol
        for (i in 1 until pts.size) {
            val ax = pts[i - 1].x * w; val ay = pts[i - 1].y * h
            val bx = pts[i].x * w; val by = pts[i].y * h
            if (x < min(ax, bx) - tol || x > max(ax, bx) + tol || y < min(ay, by) - tol || y > max(ay, by) + tol) continue
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0f) 0f else (((x - ax) * dx + (y - ay) * dy) / len2).coerceIn(0f, 1f)
            if (hypot(ax + t * dx - x, ay + t * dy - y) <= tol) return true
        }
        return false
    }
}
