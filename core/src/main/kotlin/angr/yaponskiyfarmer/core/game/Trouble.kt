package angr.yaponskiyfarmer.core.game

import kotlin.math.roundToInt
import kotlin.random.Random

/** Something small that happens on the farm while the player looks at it; one has to tap to put it right. */
enum class TroubleKind(val lastsMs: Long) {
    /** Has got something out of the barn and jumps over the field: three taps. Caught — gives it back and adds as much; got away — it is gone. */
    TANUKI(24_000),
    /** Sit down on the field: a tap for each. They like all that shines and drop it. */
    CROWS(20_000),
    /** The wind has carried away Tanaka-san's washing: a tap for each thing while it flies over. She will remember it. */
    LAUNDRY(18_000),
}

/** One thing to tap: where it is ([square], came from [was] at [since]), how many [taps] are left, when it was caught. */
data class Mark(val square: Int, val was: Int = square, val since: Long, val taps: Int = 1, val caughtAt: Long? = null)

/** What is going on now. It lives on the screen only and isn't saved. [loot] — what the tanuki carries, [prize] — coins or hearts. [overAt] — all is caught or the time is up. */
data class Trouble(val kind: TroubleKind, val from: Long, val marks: List<Mark>, val loot: Pair<Crop, Int>? = null, val prize: Int = 0, val overAt: Long? = null) {
    val caught: Int get() = marks.count { it.caughtAt != null }
}

object Troubles {
    private const val TANUKI_TAPS = 3
    private const val TANUKI_SITS_MS = 2_600L
    const val CROWS = 5
    const val WASHING = 5
    /** How long they leave the screen when it is over. */
    const val LEAVE_MS = 900L

    fun can(s: Save, k: TroubleKind): Boolean = when (k) {
        TroubleKind.TANUKI -> s.stock.any { it.value > 0 }
        TroubleKind.CROWS -> s.plots.any { it.bed != null }
        TroubleKind.LAUNDRY -> Neighbour.TANAKA in Neighbours.here(s)
    }

    fun start(s: Save, k: TroubleKind, now: Long, rnd: Random): Trouble {
        val ours = s.plots.indices.filter { s.plots[it].open }.shuffled(rnd)
        val prize = (Farm.minute(s) * Balance.TROUBLE_MINUTES).roundToInt().coerceAtLeast(10)
        return when (k) {
            TroubleKind.TANUKI -> {
                val (c, n) = s.stock.entries.filter { it.value > 0 }.random(rnd)
                Trouble(k, now, listOf(Mark(ours[0], was = ours[ours.size / 2], since = now, taps = TANUKI_TAPS)), loot = c to (prize / c.price).roundToInt().coerceIn(1, n))
            }
            TroubleKind.CROWS -> Trouble(k, now, ours.sortedBy { s.plots[it].bed == null }.take(CROWS).map { Mark(it, since = now) }, prize = prize)
            TroubleKind.LAUNDRY -> Trouble(k, now, List(WASHING) { Mark(it, since = now) }, prize = prize)
        }
    }

    /** The time goes on: the tanuki doesn't sit still, and nobody stays for ever. */
    fun step(s: Save, t: Trouble, now: Long, rnd: Random): Trouble = when {
        t.overAt != null -> t
        now - t.from >= t.kind.lastsMs -> t.copy(overAt = now)
        t.kind == TroubleKind.TANUKI && now - t.marks[0].since >= TANUKI_SITS_MS -> t.copy(marks = listOf(jump(s, t.marks[0], now, rnd)))
        else -> t
    }

    /** A tap on the mark number [i]; null — it is caught already or all is over. */
    fun tap(s: Save, t: Trouble, i: Int, now: Long, rnd: Random): Trouble? {
        val m = t.marks[i]
        if (t.overAt != null || m.caughtAt != null) return null
        val x = if (m.taps > 1) jump(s, m, now, rnd).copy(taps = m.taps - 1) else m.copy(taps = 0, caughtAt = now)
        val all = t.marks.toMutableList().also { it[i] = x }
        return t.copy(marks = all, overAt = if (all.all { it.caughtAt != null }) now else null)
    }
    private fun jump(s: Save, m: Mark, now: Long, rnd: Random) = m.copy(square = s.plots.indices.filter { s.plots[it].open && it != m.square }.random(rnd), was = m.square, since = now)

    /** What it all came to: for each thing caught — its part of the prize. */
    fun gain(t: Trouble): Int = t.prize * t.caught / t.marks.size
    fun end(s: Save, t: Trouble): Save = when (t.kind) {
        TroubleKind.TANUKI -> t.loot!!.let { (c, n) -> with(Farm) { s.copy(stock = s.stock.plus(c, if (t.caught > 0) n else -n.coerceAtMost(s.has(c)))) } }
        TroubleKind.CROWS -> s.copy(coins = s.coins + gain(t))
        TroubleKind.LAUNDRY -> if (t.caught == 0) s else Neighbours.add(s, Neighbour.TANAKA, gain(t))
    }
}
