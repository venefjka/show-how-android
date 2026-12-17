package app.showhow.render

import kotlin.math.abs
import kotlin.math.sqrt

/** Converts older eraser operations to editable, independent pen fragments. */
fun EditModel.resolveErasures(photoWidth: Int, photoHeight: Int): EditModel {
    if (objects.none { it is EditObject.Eraser }) return this
    val aspect = photoHeight.toFloat() / photoWidth
    var nextId = objects.maxOf { it.id } + 1
    val marks = mutableListOf<EditObject>()
    for (mark in objects) {
        if (mark !is EditObject.Eraser) {
            marks += mark
            continue
        }
        val pieces = marks.flatMap { existing ->
            if (existing is EditObject.Pen) {
                cut(existing, mark, aspect).mapIndexed { index, points ->
                    existing.copy(id = if (index == 0) existing.id else nextId++, points = points)
                }
            } else listOf(existing)
        }
        marks.clear()
        marks.addAll(pieces)
    }
    return copy(objects = marks)
}

private data class Span(val start: Double, val end: Double) {
    fun intersect(other: Span): Span? {
        val start = maxOf(start, other.start)
        val end = minOf(end, other.end)
        return if (end > start) Span(start, end) else null
    }
}

private val segment = Span(0.0, 1.0)

private fun cut(pen: EditObject.Pen, eraser: EditObject.Eraser, aspect: Float): List<List<NPoint>> {
    if (pen.points.isEmpty() || eraser.points.isEmpty()) return listOf(pen.points)
    val eraserSegments = if (eraser.points.size == 1) listOf(eraser.points[0] to eraser.points[0])
        else eraser.points.zipWithNext()
    // Leave room for the round cap at the end of each surviving fragment.
    val radius = (pen.width + eraser.width) / 2.0
    fun cuts(a: NPoint, b: NPoint): List<Span> = eraserSegments.flatMap { (start, end) ->
        capsuleCuts(a, b, start, end, aspect.toDouble(), radius)
    }.sortedBy { it.start }

    if (pen.points.size == 1) {
        return if (cuts(pen.points[0], pen.points[0]).isEmpty()) listOf(pen.points) else emptyList()
    }
    val pieces = mutableListOf<List<NPoint>>()
    var run = mutableListOf<NPoint>()
    fun finish() {
        if (run.isNotEmpty()) pieces += run
        run = mutableListOf()
    }
    fun append(p: NPoint) {
        if (run.lastOrNull() != p) run += p
    }
    for ((a, b) in pen.points.zipWithNext()) {
        fun point(t: Double) = when (t) {
            0.0 -> a
            1.0 -> b
            else -> NPoint((a.x + (b.x - a.x) * t).toFloat(), (a.y + (b.y - a.y) * t).toFloat())
        }
        var cursor = 0.0
        for (span in cuts(a, b)) {
            if (span.end <= cursor) continue
            if (span.start > cursor) {
                append(point(cursor))
                append(point(span.start))
            }
            finish()
            cursor = span.end
        }
        if (cursor < 1.0) {
            append(point(cursor))
            append(b)
        }
    }
    finish()
    return pieces
}

/** Intersections with the rectangular sweep and the two circular caps of an eraser segment. */
private fun capsuleCuts(
    a: NPoint, b: NPoint, start: NPoint, end: NPoint, aspect: Double, radius: Double,
): List<Span> {
    val dx = (b.x - a.x).toDouble()
    val dy = (b.y - a.y) * aspect
    val x = (a.x - start.x).toDouble()
    val y = (a.y - start.y) * aspect
    val ex = (end.x - start.x).toDouble()
    val ey = (end.y - start.y) * aspect
    if (minOf(x, x + dx) > maxOf(0.0, ex) + radius || maxOf(x, x + dx) < minOf(0.0, ex) - radius ||
        minOf(y, y + dy) > maxOf(0.0, ey) + radius || maxOf(y, y + dy) < minOf(0.0, ey) - radius
    ) return emptyList()
    val d2 = dx * dx + dy * dy
    fun cap(cx: Double, cy: Double): Span? {
        val c = cx * cx + cy * cy - radius * radius
        if (d2 == 0.0) return segment.takeIf { c < 0 }
        val dot = cx * dx + cy * dy
        val discriminant = dot * dot - d2 * c
        if (discriminant <= 0) return null
        val root = sqrt(discriminant)
        return Span((-dot - root) / d2, (-dot + root) / d2).intersect(segment)
    }
    val length = sqrt(ex * ex + ey * ey)
    if (length == 0.0) return listOfNotNull(cap(x, y))
    fun clip(origin: Double, delta: Double, low: Double, high: Double): Span? {
        if (abs(delta) < 1e-12) return segment.takeIf { origin in low..high }
        val lo = (low - origin) / delta
        val hi = (high - origin) / delta
        return Span(minOf(lo, hi), maxOf(lo, hi)).intersect(segment)
    }
    val along = clip((x * ex + y * ey) / length, (dx * ex + dy * ey) / length, 0.0, length)
    val across = clip((y * ex - x * ey) / length, (dy * ex - dx * ey) / length, -radius, radius)
    return listOfNotNull(cap(x, y), cap(x - ex, y - ey), across?.let { along?.intersect(it) })
}
