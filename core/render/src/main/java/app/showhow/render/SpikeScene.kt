package app.showhow.render

import kotlin.random.Random

/** A reproducible heavy edit for the feasibility spike: 50 objects of every kind. */
object SpikeScene {
    fun model(seed: Int = 7, rotation: Int = 0, mirror: Boolean = false): EditModel {
        val r = Random(seed)
        val colors = intArrayOf(0xFFE75B50.toInt(), 0xFF2EA043.toInt(), 0xFF2F6FED.toInt(), 0xFFFFFFFF.toInt(), 0xFF151515.toInt())
        fun c() = colors[r.nextInt(colors.size)]
        fun p() = NPoint(0.05f + r.nextFloat() * 0.9f, 0.05f + r.nextFloat() * 0.9f)
        fun box(): NRect { val a = p(); val dw = 0.05f + r.nextFloat() * 0.25f; val dh = 0.05f + r.nextFloat() * 0.2f
            return NRect(a.x.coerceAtMost(0.7f), a.y.coerceAtMost(0.75f), (a.x.coerceAtMost(0.7f) + dw), (a.y.coerceAtMost(0.75f) + dh)) }
        fun scribble(n: Int): List<NPoint> { var x = r.nextFloat() * 0.8f + 0.1f; var y = r.nextFloat() * 0.8f + 0.1f
            return List(n) { x = (x + (r.nextFloat() - 0.5f) * 0.03f).coerceIn(0f, 1f); y = (y + (r.nextFloat() - 0.5f) * 0.03f).coerceIn(0f, 1f); NPoint(x, y) } }
        val widths = floatArrayOf(7f, 12f, 20f).map { it / 1280f }
        var id = 0L
        val objs = buildList<EditObject> {
            repeat(18) { add(EditObject.Pen(++id, scribble(120), c(), widths[r.nextInt(3)])) }
            repeat(3) { add(EditObject.Eraser(++id, scribble(80), 28f / 1280f)) }
            repeat(9) { add(EditObject.Arrow(++id, p(), p(), c(), widths[r.nextInt(3)])) }
            repeat(7) { add(EditObject.Rect(++id, box(), c(), widths[r.nextInt(3)], filled = it == 0)) }
            repeat(6) { add(EditObject.Ellipse(++id, box(), c(), widths[r.nextInt(3)])) }
            val words = listOf("Снять крышку", "Здесь", "Защёлка", "Не тянуть!", "Винт M3", "Поддон\nвынуть", "2 мм")
            repeat(7) { add(EditObject.Text(++id, p().let { NPoint(it.x.coerceAtMost(0.7f), it.y.coerceAtMost(0.9f)) }, words[it], c(), 58f / 1280f, background = it % 2 == 0)) }
        }
        return EditModel(crop = NRect(0.05f, 0.04f, 0.97f, 0.95f), rotation = rotation, mirror = mirror, objects = objs)
    }
}
