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

class Sprite(val ops: List<Op>) {
    /** Left, top, right, bottom: enough to know that it is off the screen. */
    val box: FloatArray by lazy {
        val b = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (op in ops) {
            val w = op.stroke / 2
            fun see(x: Float, y: Float) { b[0] = minOf(b[0], x - w); b[1] = minOf(b[1], y - w); b[2] = maxOf(b[2], x + w); b[3] = maxOf(b[3], y + w) }
            for (s in op.path) when (s) {
                is Seg.Move -> see(s.x, s.y)
                is Seg.Line -> see(s.x, s.y)
                is Seg.Quad -> { see(s.x1, s.y1); see(s.x, s.y) }
                is Seg.Cubic -> { see(s.x1, s.y1); see(s.x2, s.y2); see(s.x, s.y) }
                Seg.Close -> {}
            }
        }
        b
    }
}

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
    /** Several ellipses (x, y, rx, ry) of one colour as one path: a tree's crown. */
    fun ellipses(color: Int, all: List<FloatArray>, alpha: Float = 1f) = add(all.flatMap { oval(it[0], it[1], it[2], it[3]) }, color, alpha, 0f)
    fun ring(color: Int, width: Number, cx: Number, cy: Number, r: Number) = add(oval(cx, cy, r, r), color, 1f, width.toFloat())

    /** A box standing on the ground, seen in the isometric view: from (u0, v0) to (u1, v1), from h0 to h1 up. */
    fun box(u0: Double, u1: Double, v0: Double, v1: Double, h0: Int, h1: Int, top: Int, left: Int, right: Int) {
        poly(left, Iso.p(u0, v1, h0), Iso.p(u1, v1, h0), Iso.p(u1, v1, h1), Iso.p(u0, v1, h1))
        poly(right, Iso.p(u1, v1, h0), Iso.p(u1, v0, h0), Iso.p(u1, v0, h1), Iso.p(u1, v1, h1))
        poly(top, Iso.p(u0, v0, h1), Iso.p(u1, v0, h1), Iso.p(u1, v1, h1), Iso.p(u0, v1, h1))
    }
    /** A flat piece on a box's near left side. */
    fun side(color: Int, u0: Double, u1: Double, v: Double, h0: Int, h1: Int) = poly(color, Iso.p(u0, v, h0), Iso.p(u1, v, h0), Iso.p(u1, v, h1), Iso.p(u0, v, h1))
    /** A flat piece on a box's near right side. */
    fun face(color: Int, u: Double, v0: Double, v1: Double, h0: Int, h1: Int) = poly(color, Iso.p(u, v0, h0), Iso.p(u, v1, h0), Iso.p(u, v1, h1), Iso.p(u, v0, h1))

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
        private val token = Regex("-?(?:\\d+\\.?\\d*|\\.\\d+)(?:E-?\\d+)?|[A-Za-z]")   // «4.7E-7»: that is how Kotlin writes a number close to zero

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
