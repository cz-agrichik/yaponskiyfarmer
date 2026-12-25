package angr.yaponskiyfarmer.core.write

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** Why a stroke is not taken. The words are the app's (Texts.kt). What it costs — Writing.draw. */
enum class Remark {
    /** A stroke of this sign, drawn well, but its turn hasn't come yet. */
    ORDER,
    /** The right stroke from the wrong end. */
    BACKWARDS,
    /** The right stroke in another place. */
    ASIDE,
    /** Two strokes without lifting the finger. */
    JOINED,
    /** It began well and stopped halfway. */
    SHORT,
    WRONG,
}

/**
 * Looks at one stroke drawn by hand: is it the one that comes next? It is compared with the KanjiVG stroke on the phone itself: no net,
 * no trained model. A shaky hand, a stroke a little aside or a little longer is fine; another stroke, another order or direction is not.
 */
object Judge {
    /** null — it is the right one. */
    fun stroke(drawn: Stroke, sign: Char, index: Int): Remark? {
        val shape = Shapes.of(sign)!!; val all = shape.strokes
        val got = Line(drawn); val want = Line(all[index])
        val cost = far(got, want)
        val back = far(Line(drawn.reversed()), want)
        // twin strokes (the two bars of き, the marks ゛) differ only by place: the one drawn plainly where the other belongs is the other
        val twin = (index + 1 until all.size).any { val t = Line(all[it]); apart(got, t) < apart(got, want) * TWIN && far(got, t) <= LIMIT }
        if (cost <= LIMIT && cost <= back * 1.15f) return if (twin && apart(got, want) > TWIN_FROM) Remark.ORDER else null
        // one of the strokes to come, and rather it than this one from the wrong end
        val later = (index + 1 until all.size).minOfOrNull { far(got, Line(all[it])) }
        if (later != null && later <= LIMIT * .9f && later < back) return Remark.ORDER
        if (back <= LIMIT) return if (index in shape.eitherWay) null else Remark.BACKWARDS
        val next = all.getOrNull(index + 1)
        if (next != null && far(got, Line(all[index] + next)) < min(LIMIT, cost)) return Remark.JOINED
        if (got.length < want.length * .72f && got.length > want.length * .2f && far(got, Line(Line.begin(all[index], got.length / want.length))) < LIMIT * .8f) return Remark.SHORT
        return if (far(got, want, place = false) <= LIMIT * SAME) Remark.ASIDE else Remark.WRONG
    }

    /** 0 — the same stroke in the same place, about .1 — a careless hand, over LIMIT — something else. [place] = false — wherever it lies. */
    fun far(a: Line, b: Line, place: Boolean = true): Float {
        var shape = 0f; var turn = 0f
        for (k in 0 until Line.N) {
            shape += hypot((a.x[k] - a.cx) - (b.x[k] - b.cx), (a.y[k] - a.cy) - (b.y[k] - b.cy))
            turn += (1 - cos(a.turn[k] - b.turn[k])) / 2
        }
        // on a short dash the direction trembles and the length says little
        val weight = (max(a.length, b.length) / .3f).coerceIn(.35f, 1f)
        val aside = if (place) (apart(a, b) - FREE).coerceAtLeast(0f) else 0f
        return shape / Line.N * .8f + aside * .55f + turn / Line.N * .42f * weight + abs(ln(max(a.length, .02f) / max(b.length, .02f))).coerceAtMost(2f) * .07f * weight
    }

    private fun apart(a: Line, b: Line) = hypot(a.cx - b.cx, a.cy - b.cy)

    /** The stroke may lie this far from its place for nothing: on empty paper nobody knows where to begin. */
    private const val FREE = .065f
    const val LIMIT = .185f
    /** How like the model a stroke has to be to be called the same one in another place. */
    private const val SAME = .6f
    private const val TWIN = .4f
    private const val TWIN_FROM = .095f
}

/** A stroke cut into N equal steps, with its middle, length and the direction at each step. */
class Line(s: Stroke) {
    val x = FloatArray(N); val y = FloatArray(N); val turn = FloatArray(N)
    val cx: Float; val cy: Float; val length: Float = length(s)

    init {
        even(s, N).forEachIndexed { i, p -> x[i] = p.x; y[i] = p.y }
        cx = x.average().toFloat(); cy = y.average().toFloat()
        for (i in 0 until N) { val a = max(i - 2, 0); val b = min(i + 2, N - 1); turn[i] = atan2(y[b] - y[a], x[b] - x[a]) }
    }

    companion object {
        const val N = 24
        /** The first [part] of a stroke. */
        fun begin(s: Stroke, part: Float): Stroke = even(s, 48).take((48 * part).toInt().coerceIn(2, 48))
    }
}

fun length(s: Stroke): Float { var l = 0f; for (i in 1 until s.size) l += hypot(s[i].x - s[i - 1].x, s[i].y - s[i - 1].y); return l }

/** [n] points of a stroke, equally far from each other. */
fun even(line: Stroke, n: Int): Stroke {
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
