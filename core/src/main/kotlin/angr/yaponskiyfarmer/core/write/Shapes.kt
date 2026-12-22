package angr.yaponskiyfarmer.core.write

import angr.yaponskiyfarmer.core.art.Seg
import angr.yaponskiyfarmer.core.art.SpriteBuilder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/** A point of a stroke; the sign's square is 0…1 × 0…1, y goes down. */
data class Pt(val x: Float, val y: Float)
typealias Stroke = List<Pt>

/** A sign as it should be written: the strokes in order and direction. [paths] — the same strokes as curves, for drawing (109 × 109). */
class Shape(val sign: Char, val paths: List<List<Seg>>) {
    val strokes: List<Stroke> = paths.map { flatten(it) }
    internal val ready = Prepared(strokes)

    companion object {
        const val BOX = 109f
        private fun flatten(path: List<Seg>): Stroke {
            val out = ArrayList<Pt>()
            var x = 0f; var y = 0f
            for (s in path) when (s) {
                is Seg.Move -> { x = s.x; y = s.y; out += Pt(x / BOX, y / BOX) }
                is Seg.Line -> { x = s.x; y = s.y; out += Pt(x / BOX, y / BOX) }
                is Seg.Cubic -> {
                    for (i in 1..12) {
                        val t = i / 12f; val u = 1 - t
                        out += Pt((u * u * u * x + 3 * u * u * t * s.x1 + 3 * u * t * t * s.x2 + t * t * t * s.x) / BOX, (u * u * u * y + 3 * u * u * t * s.y1 + 3 * u * t * t * s.y2 + t * t * t * s.y) / BOX)
                    }
                    x = s.x; y = s.y
                }
                is Seg.Quad, Seg.Close -> error("KanjiVG has only curves")
            }
            return out
        }
    }
}

/** The strokes of all the kana (KanjiVG). */
object Shapes {
    val all: Map<Char, Shape> by lazy {
        Shapes::class.java.getResourceAsStream("/kana/strokes.txt")!!.use { it.readBytes().toString(Charsets.UTF_8) }.lines().filter { it.isNotBlank() && !it.startsWith("#") }
            .associate { l -> val (c, d) = l.split(';', limit = 2); c[0] to Shape(c[0], d.split('|').map { SpriteBuilder.parse(it) }) }
    }
    fun of(sign: Char): Shape? = all[sign]
    /** The signs of the same alphabet: what a drawing may be taken for. */
    fun alphabet(sign: Char): List<Shape> = if (sign in 'ぁ'..'ゖ') hiragana else katakana
    private val hiragana by lazy { all.values.filter { it.sign in 'ぁ'..'ゖ' } }
    private val katakana by lazy { all.values.filter { it.sign in 'ァ'..'ヶ' } }
}

/** Strokes brought to one size and place and cut into equal steps, ready to be compared. */
internal class Prepared(strokes: List<Stroke>) {
    /** N points a stroke, around (0, 0), the larger side of the whole sign is 1. */
    val lines: List<FloatArray>
    /** Which way the stroke goes at each point. */
    val turns: List<FloatArray>
    /** The whole drawing as CLOUD points evenly along the ink: x, y and the direction. */
    val cloud: FloatArray

    init {
        val even = strokes.map { resample(it, N) }
        val xs = even.flatMap { l -> l.map { it.x } }; val ys = even.flatMap { l -> l.map { it.y } }
        val x0 = xs.min(); val x1 = xs.max(); val y0 = ys.min(); val y1 = ys.max()
        val k = 1f / max(max(x1 - x0, y1 - y0), .08f)
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        lines = even.map { l -> FloatArray(N * 2) { i -> if (i % 2 == 0) (l[i / 2].x - cx) * k else (l[i / 2].y - cy) * k } }
        turns = lines.map { l -> FloatArray(N) { i -> val a = max(i - 1, 0); val b = minOf(i + 1, N - 1); atan2(l[b * 2 + 1] - l[a * 2 + 1], l[b * 2] - l[a * 2]) } }
        val lengths = lines.map { l -> (1 until N).sumOf { hypot(l[it * 2] - l[it * 2 - 2], l[it * 2 + 1] - l[it * 2 - 1]).toDouble() } }
        val total = lengths.sum().coerceAtLeast(1e-6)
        val c = ArrayList<Float>(CLOUD * 3)
        for (s in lines.indices) {
            val n = max(2, Math.round(CLOUD * lengths[s] / total).toInt())
            for (i in 0 until n) { val j = (i * (N - 1f) / (n - 1)).toInt().coerceAtMost(N - 1); c += lines[s][j * 2]; c += lines[s][j * 2 + 1]; c += turns[s][j] }
        }
        cloud = c.toFloatArray()
    }

    companion object {
        const val N = 24
        const val CLOUD = 48

        fun resample(line: Stroke, n: Int): Stroke {
            if (line.size == 1) return List(n) { line[0] }
            val at = FloatArray(line.size)
            for (i in 1 until line.size) at[i] = at[i - 1] + hypot(line[i].x - line[i - 1].x, line[i].y - line[i - 1].y)
            val all = at.last()
            if (all == 0f) return List(n) { line[0] }
            var i = 1
            return List(n) { k ->
                val d = all * k / (n - 1)
                while (i < line.size - 1 && at[i] < d) i++
                val t = if (at[i] == at[i - 1]) 0f else ((d - at[i - 1]) / (at[i] - at[i - 1])).coerceIn(0f, 1f)
                Pt(line[i - 1].x + (line[i].x - line[i - 1].x) * t, line[i - 1].y + (line[i].y - line[i - 1].y) * t)
            }
        }
    }
}

/** How far drawings are from each other; 0 — the same, about .1 — a careless hand, over .2 — something else. */
internal object Compare {
    private const val N = Prepared.N

    /** One stroke with another, [back] — the first one taken from its end. */
    fun line(a: Prepared, i: Int, b: Prepared, j: Int, back: Boolean): Float {
        val p = a.lines[i]; val q = b.lines[j]; val u = a.turns[i]; val v = b.turns[j]
        var px = 0f; var py = 0f; var qx = 0f; var qy = 0f
        for (k in 0 until N) { px += p[k * 2]; py += p[k * 2 + 1]; qx += q[k * 2]; qy += q[k * 2 + 1] }
        px /= N; py /= N; qx /= N; qy /= N
        var place = 0f; var shape = 0f; var turn = 0f
        for (k in 0 until N) {
            val m = if (back) N - 1 - k else k
            place += hypot(p[m * 2] - q[k * 2], p[m * 2 + 1] - q[k * 2 + 1])
            shape += hypot((p[m * 2] - px) - (q[k * 2] - qx), (p[m * 2 + 1] - py) - (q[k * 2 + 1] - qy))
            turn += (1 - cos(u[m] - v[k] + if (back) Math.PI.toFloat() else 0f)) / 2
        }
        return (.55f * place + .45f * shape) / N + .1f * turn / N
    }

    /** The whole ink with the whole ink: every point looks for the nearest one. The number of strokes and their order don't matter. */
    fun cloud(a: Prepared, b: Prepared): Float = (half(a.cloud, b.cloud) + half(b.cloud, a.cloud)) / 2
    /** How far the ink is from the stroke [i] of the model. */
    fun bare(m: Prepared, i: Int, ink: Prepared): Float {
        val l = m.lines[i]; val t = m.turns[i]
        return half(FloatArray(N * 3) { k -> when (k % 3) { 0 -> l[k / 3 * 2]; 1 -> l[k / 3 * 2 + 1]; else -> t[k / 3] } }, ink.cloud)
    }
    private fun half(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices step 3) {
            var best = 10f
            for (j in b.indices step 3) {
                val x = a[i] - b[j]; val y = a[i + 1] - b[j + 1]
                val d2 = x * x + y * y
                if (d2 < best * best) { val t = cos(a[i + 2] - b[j + 2]); val e = sqrt(d2) + .06f * (1 - t * t); if (e < best) best = e }
            }
            sum += best
        }
        return sum / (a.size / 3)
    }
}
