package angr.yaponskiyfarmer.core.write

import kotlin.math.abs
import kotlin.math.hypot

/** What to say about a drawing. The words are the app's (Texts.kt); strokes are counted from 0. */
sealed interface Remark {
    data class Count(val need: Int, val got: Int) : Remark
    /** There is no ink where this stroke should be. */
    data class Missing(val stroke: Int) : Remark
    data object Order : Remark
    data class Backwards(val stroke: Int) : Remark
    data class Crooked(val stroke: Int) : Remark
    data class LooksLike(val sign: Char) : Remark
    data object Unlike : Remark
}

enum class Grade { FINE, FAIR, WRONG }

/** [percent] — how near to the model; FINE and FAIR count as a right answer, FAIR — with something to mend. */
class Verdict(val grade: Grade, val percent: Int, val remarks: List<Remark>) { val right: Boolean get() = grade != Grade.WRONG }

/**
 * Looks at strokes drawn by hand and says how right they are. Everything is compared with the KanjiVG strokes on the phone itself:
 * no net, no trained model. It is lenient to size, place and a shaky hand, and strict to one sign being taken for another.
 */
object Judge {
    /** Two strokes some people write the other way round: ヒ's upper one. */
    private val eitherWay = setOf('ヒ' to 0, 'ビ' to 0, 'ピ' to 0)

    private class Match(val distance: Float, val order: IntArray?, val back: BooleanArray?, val costs: FloatArray?)

    /** The strokes against the model's, any order, the best pairs. */
    private fun byStrokes(ink: Prepared, m: Prepared): Match {
        val n = ink.lines.size
        val cost = Array(n) { FloatArray(n) }; val back = Array(n) { BooleanArray(n) }
        for (i in 0 until n) for (j in 0 until n) {
            val f = Compare.line(ink, i, m, j, false); val b = Compare.line(ink, i, m, j, true)
            back[i][j] = b < f * .7f
            cost[i][j] = if (back[i][j]) b + BACK else f
        }
        // the best way to give each stroke its pair
        val best = FloatArray(1 shl n) { Float.MAX_VALUE }; val from = IntArray(1 shl n)
        best[0] = 0f
        for (mask in 0 until (1 shl n)) {
            val i = Integer.bitCount(mask)
            if (i == n || best[mask] == Float.MAX_VALUE) continue
            for (j in 0 until n) if (mask and (1 shl j) == 0) { val x = best[mask] + cost[i][j]; val to = mask or (1 shl j); if (x < best[to]) { best[to] = x; from[to] = j } }
        }
        val order = IntArray(n); var mask = (1 shl n) - 1
        for (i in n - 1 downTo 0) { order[i] = from[mask]; mask = mask xor (1 shl from[mask]) }
        val costs = FloatArray(n) { cost[it][order[it]] }
        // a long stroke weighs more than a dot, but a dot in a wrong place is seen, too
        return Match(costs.average().toFloat() * .7f + costs.max() * .3f, order, BooleanArray(n) { back[it][order[it]] }, costs)
    }

    /** Fewer strokes than needed: the model without which strokes fits best? Its first gap and how well it fits. */
    private fun without(ink: Prepared, model: Shape): Pair<Int, Float>? {
        val need = model.strokes.size; val n = ink.lines.size
        if (need > MAX_STROKES) return null
        return (0 until (1 shl need)).filter { Integer.bitCount(it) == n }.map { mask ->
            val kept = model.strokes.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            (0 until need).first { mask and (1 shl it) == 0 } to byStrokes(ink, Prepared(kept)).distance
        }.minByOrNull { it.second }
    }

    private fun match(ink: Prepared, m: Prepared): Match {
        val n = ink.lines.size; val need = m.lines.size
        if (n != need || n > MAX_STROKES) return Match(Compare.cloud(ink, m) * CLOUD + ODD * abs(n - need).coerceAtMost(3), null, null, null)
        return byStrokes(ink, m)
    }

    fun look(strokes: List<Stroke>, sign: Char): Verdict {
        val model = Shapes.of(sign) ?: error("Нет черт для «$sign»")
        val drawn = strokes.filter { it.isNotEmpty() }
        if (drawn.isEmpty()) return Verdict(Grade.WRONG, 0, listOf(Remark.Count(model.strokes.size, 0)))
        val ink = Prepared(drawn)
        val mine = match(ink, model.ready)
        var other: Shape? = null; var otherAt = Float.MAX_VALUE
        for (s in Shapes.alphabet(sign)) if (s.sign != sign) { val d = match(ink, s.ready).distance; if (d < otherAt) { otherAt = d; other = s } }

        val percent = (100 - (mine.distance - EASY).coerceAtLeast(0f) / (LIMIT - EASY) * 45).toInt().coerceIn(5, 100)
        if (otherAt < mine.distance * CLEARER) return Verdict(Grade.WRONG, percent.coerceAtMost(50), listOf(Remark.LooksLike(other!!.sign)))
        val remarks = ArrayList<Remark>()
        if (drawn.size != model.strokes.size) {
            // two strokes joined in one — a trifle; a stroke that isn't there — a mistake
            if (drawn.size < model.strokes.size) without(ink, model)?.let { (gap, distance) ->
                if (distance < mine.distance * .65f || Compare.bare(model.ready, gap, ink) > BARE) return Verdict(Grade.WRONG, percent.coerceAtMost(50), listOf(Remark.Missing(gap)))
            }
            remarks += Remark.Count(model.strokes.size, drawn.size)
        }
        if (mine.order != null) {
            if (mine.order.indices.any { mine.order[it] != it }) remarks += Remark.Order
            for (i in mine.order.indices) if (mine.back!![i] && (sign to mine.order[i]) !in eitherWay) remarks += Remark.Backwards(mine.order[i])
            val worst = mine.costs!!.indices.maxBy { mine.costs[it] }
            if (mine.costs[worst] > CROOKED && remarks.none { it is Remark.Backwards }) remarks += Remark.Crooked(mine.order[worst])
        }
        if (mine.distance > LIMIT) return Verdict(Grade.WRONG, percent.coerceAtMost(50), if (remarks.any { it is Remark.Count || it is Remark.Crooked }) remarks else remarks + Remark.Unlike)
        return Verdict(if (remarks.isEmpty()) Grade.FINE else Grade.FAIR, percent, remarks.take(2))
    }

    /** What the drawing looks like most of all — among the signs of [like]'s alphabet. */
    fun guess(strokes: List<Stroke>, like: Char): Char { val ink = Prepared(strokes); return Shapes.alphabet(like).minBy { match(ink, it.ready).distance }.sign }

    /**
     * A stroke drawn over the grey model: is it the one that comes next? Here the place counts as it is, nothing is moved.
     * null — fine, otherwise what is wrong with it.
     */
    fun traced(stroke: Stroke, sign: Char, index: Int): Remark? {
        val want = Prepared.resample(Shapes.of(sign)!!.strokes[index], Prepared.N)
        val got = Prepared.resample(stroke, Prepared.N)
        fun far(back: Boolean) = want.indices.map { i -> val p = got[if (back) got.size - 1 - i else i]; hypot(p.x - want[i].x, p.y - want[i].y) }.average()
        val f = far(false); val b = far(true)
        return when { f <= TRACE && (f <= b || f < TRACE / 2) -> null; b < f && b <= TRACE -> if ((sign to index) in eitherWay) null else Remark.Backwards(index); else -> Remark.Crooked(index) }
    }

    private const val MAX_STROKES = 7
    private const val BACK = .03f       // a stroke drawn from the wrong end
    private const val CLOUD = 1.55f     // the whole-ink distance is smaller by nature; brings it to the strokes' scale
    private const val ODD = .025f       // for each stroke too many or too few
    private const val BARE = .1f      // no ink nearer than this to a stroke — it wasn't drawn
    private const val EASY = .045f      // nearer than this — a hundred per cent
    private const val LIMIT = .195f      // farther than this — not the sign
    private const val CROOKED = .19f    // one stroke is this far from its model
    private const val CLEARER = .75f    // another sign is this much nearer — then it is the other sign
    private const val TRACE = .115
}
