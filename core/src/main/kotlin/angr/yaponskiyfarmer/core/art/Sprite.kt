package angr.yaponskiyfarmer.core.art

/** Pictures drawn by code: a list of filled and stroked paths. No Android here — the app draws them with Compose (SpriteDraw.kt). */
sealed interface Seg {
    class Move(val x: Float, val y: Float) : Seg
    class Line(val x: Float, val y: Float) : Seg
    class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : Seg
    class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : Seg
    data object Close : Seg
}

/** [stroke] 0 — filled, otherwise the line's width. [color] — ARGB. */
class Op(val path: List<Seg>, val color: Int, val stroke: Float)

class Sprite(val ops: List<Op>)

fun sprite(draw: SpriteBuilder.() -> Unit) = Sprite(SpriteBuilder().apply(draw).ops)

class SpriteBuilder {
    val ops = ArrayList<Op>()
    private var dx = 0f
    private var dy = 0f
    private var k = 1f

    /** Draw the block moved to (x, y) and scaled. */
    fun at(x: Number, y: Number, scale: Number = 1, draw: SpriteBuilder.() -> Unit) {
        val (ox, oy, ok) = Triple(dx, dy, k)
        dx += x.toFloat() * k; dy += y.toFloat() * k; k *= scale.toFloat()
        draw()
        dx = ox; dy = oy; k = ok
    }

    /** [d] — an SVG path (M L H V Q C Z, both cases); [color] — 0xRRGGBB. */
    fun fill(color: Int, d: String, alpha: Float = 1f) = add(parse(d), color, alpha, 0f)
    fun stroke(color: Int, width: Number, d: String) = add(parse(d), color, 1f, width.toFloat())

    fun poly(color: Int, vararg p: Pair<Float, Float>, alpha: Float = 1f) =
        add(p.mapIndexed { i, (x, y) -> if (i == 0) Seg.Move(x, y) else Seg.Line(x, y) } + Seg.Close, color, alpha, 0f)

    fun ellipse(color: Int, cx: Number, cy: Number, rx: Number, ry: Number = rx, alpha: Float = 1f) = add(oval(cx, cy, rx, ry), color, alpha, 0f)
    fun ring(color: Int, width: Number, cx: Number, cy: Number, r: Number) = add(oval(cx, cy, r, r), color, 1f, width.toFloat())

    private fun oval(cx: Number, cy: Number, rx: Number, ry: Number): List<Seg> {
        val x = cx.toFloat(); val y = cy.toFloat(); val a = rx.toFloat(); val b = ry.toFloat(); val c = .5523f
        return listOf(Seg.Move(x + a, y), Seg.Cubic(x + a, y + b * c, x + a * c, y + b, x, y + b), Seg.Cubic(x - a * c, y + b, x - a, y + b * c, x - a, y),
            Seg.Cubic(x - a, y - b * c, x - a * c, y - b, x, y - b), Seg.Cubic(x + a * c, y - b, x + a, y - b * c, x + a, y), Seg.Close)
    }

    fun add(path: List<Seg>, color: Int, alpha: Float, stroke: Float) {
        fun x(v: Float) = v * k + dx
        fun y(v: Float) = v * k + dy
        ops += Op(path.map {
            when (it) {
                is Seg.Move -> Seg.Move(x(it.x), y(it.y))
                is Seg.Line -> Seg.Line(x(it.x), y(it.y))
                is Seg.Quad -> Seg.Quad(x(it.x1), y(it.y1), x(it.x), y(it.y))
                is Seg.Cubic -> Seg.Cubic(x(it.x1), y(it.y1), x(it.x2), y(it.y2), x(it.x), y(it.y))
                Seg.Close -> it
            }
        }, (color and 0xFFFFFF) or ((alpha * 255).toInt() shl 24), stroke * k)
    }

    companion object {
        private val token = Regex("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)")

        fun parse(d: String): List<Seg> {
            val t = token.findAll(d).map { it.value }.toList()
            val out = ArrayList<Seg>()
            var i = 0; var x = 0f; var y = 0f; var sx = 0f; var sy = 0f; var cmd = 'M'
            fun n() = t[i++].toFloat()
            while (i < t.size) {
                if (t[i][0].isLetter()) cmd = t[i++][0]
                val rx = if (cmd.isLowerCase()) x else 0f
                val ry = if (cmd.isLowerCase()) y else 0f
                when (cmd.uppercaseChar()) {
                    'M' -> { x = rx + n(); y = ry + n(); sx = x; sy = y; out += Seg.Move(x, y); cmd = if (cmd == 'm') 'l' else 'L' }
                    'L' -> { x = rx + n(); y = ry + n(); out += Seg.Line(x, y) }
                    'H' -> { x = rx + n(); out += Seg.Line(x, y) }
                    'V' -> { y = ry + n(); out += Seg.Line(x, y) }
                    'Q' -> { val a = rx + n(); val b = ry + n(); x = rx + n(); y = ry + n(); out += Seg.Quad(a, b, x, y) }
                    'C' -> { val a = rx + n(); val b = ry + n(); val c = rx + n(); val e = ry + n(); x = rx + n(); y = ry + n(); out += Seg.Cubic(a, b, c, e, x, y) }
                    'Z' -> { x = sx; y = sy; out += Seg.Close }
                    else -> error("SVG path: $cmd in $d")
                }
            }
            return out
        }
    }
}
