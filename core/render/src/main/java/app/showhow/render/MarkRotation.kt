package app.showhow.render

import kotlin.math.cos
import kotlin.math.sin

val NRect.center: NPoint get() = NPoint((left + right) / 2, (top + bottom) / 2)

val EditObject.angleDegrees: Float
    get() = when (this) {
        is EditObject.Rect -> angleDegrees
        is EditObject.Ellipse -> angleDegrees
        is EditObject.Text -> angleDegrees
        else -> 0f
    }

/** Rotate in photo pixels, where both axes use the same physical unit. */
fun NPoint.rotatedAround(center: NPoint, degrees: Float, width: Int, height: Int): NPoint {
    if (degrees == 0f) return this
    val radians = Math.toRadians(degrees.toDouble())
    val dx = (x - center.x) * width
    val dy = (y - center.y) * height
    val cosine = cos(radians).toFloat()
    val sine = sin(radians).toFloat()
    return NPoint(center.x + (dx * cosine - dy * sine) / width, center.y + (dx * sine + dy * cosine) / height)
}

fun EditObject.turned(center: NPoint, degrees: Float, width: Int, height: Int): EditObject {
    fun NPoint.turn() = rotatedAround(center, degrees, width, height)
    val angle = (angleDegrees + degrees) % 360f
    return when (this) {
        is EditObject.Pen -> copy(points = points.map { it.turn() })
        is EditObject.Arrow -> copy(from = from.turn(), to = to.turn())
        is EditObject.Rect -> copy(angleDegrees = angle)
        is EditObject.Ellipse -> copy(angleDegrees = angle)
        is EditObject.Text -> copy(angleDegrees = angle)
        is EditObject.Eraser -> this
    }
}
