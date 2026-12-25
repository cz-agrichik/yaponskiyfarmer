package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Trouble
import angr.yaponskiyfarmer.core.game.TroubleKind
import angr.yaponskiyfarmer.core.game.Troubles
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/** Where the troubles are on the farm's picture: the same places are drawn and tapped. */
object TroubleScene {
    /** The mark's number and the pictures it is made of; the first one is what the finger looks for. */
    class Spot(val mark: Int, val x: Float, val y: Float, val pictures: List<Placed>)

    private const val JUMP_MS = 420f
    private const val COME_MS = 900f
    private const val NEAR = 40f      // so close to its middle a tap counts: wider than the picture, fingers are thick
    private fun place(i: Int) = Iso.x(i % Field.SIZE + .5f, i / Field.SIZE + .5f) to Iso.y(i % Field.SIZE + .5f, i / Field.SIZE + .5f)
    private fun ease(t: Float) = t * t * (3 - 2 * t)

    fun spots(t: Trouble, now: Long): List<Spot> = t.marks.mapIndexedNotNull { i, m ->
        // how far it is on its way off, 0…1
        val gone = (m.caughtAt ?: t.overAt)?.let { (now - it) / Troubles.LEAVE_MS.toFloat() } ?: 0f
        if (gone >= 1f) return@mapIndexedNotNull null
        when (t.kind) {
            TroubleKind.TANUKI -> {
                val (x0, y0) = place(m.was); val (x1, y1) = place(m.square)
                val j = ((now - m.since) / JUMP_MS).coerceIn(0f, 1f); val e = ease(j)
                val caught = m.caughtAt != null
                // caught — bows and melts away; got away — runs off with the loot
                val x = x0 + (x1 - x0) * e + (if (caught) 0f else gone * 260f); val y = y0 + (y1 - y0) * e
                val up = sin(j * PI.toFloat()) * 46f + (if (j == 1f) abs(sin(now % 100_000 / 130f)) * 2.5f else 0f) + (if (caught) 0f else abs(sin(gone * 9f)) * 14f)
                val a = if (caught) 1f - gone else 1f - gone * gone
                val loot = t.loot!!.first
                Spot(i, x, y - up - 22, listOfNotNull(Placed(Art.tanuki, x, y - up, 1.35f, alpha = a), if (caught) null else Placed(Art.icon(loot), x + 22, y - up - 20, 1.05f, alpha = a)))
            }
            TroubleKind.CROWS -> {
                val (x1, y1) = place(m.square)
                val come = ((now - t.from - i * 160) / COME_MS).coerceIn(0f, 1f)
                val fly = come < 1f || gone > 0f
                val x = x1 - (1 - ease(come)) * 170 + gone * 190; val y = y1 - 14 - (1 - ease(come)) * 190 - gone * gone * 60 - gone * 150
                val hop = if (fly) 0f else abs(sin((now % 100_000) / 210f + i * 1.7f)) * 3f
                val coin = m.caughtAt?.let { Placed(Art.coinIcon, x1, y1 - 14 + gone * 10, .8f, alpha = 1f - gone * .4f) }
                Spot(i, x, y - hop - 12, listOfNotNull(Placed(if (fly) Art.crowUp else Art.crow, x, y - hop, 1.35f, alpha = 1f - gone * .5f), coin))
            }
            TroubleKind.LAUNDRY -> {
                val time = ((m.caughtAt ?: now) - t.from) / t.kind.lastsMs.toFloat()
                val part = ((time - i * .055f) / .72f).coerceIn(0f, 1f)        // one after another, across the whole farm
                val x = -330f + 660f * part; val wave = part * 9f + i * 1.3f
                val y = 24f + i * 44f + sin(wave) * 26f
                if (part <= 0f || part >= 1f) null
                else Spot(i, x, y, listOf(Placed(Art.washing[i % Art.washing.size], x, y - gone * 30, 1.35f + gone * .4f, lean = sin(wave * 1.7f) * .35f, alpha = 1f - gone)))
            }
        }
    }

    /** The mark under the finger: the nearest one that isn't caught. */
    fun at(t: Trouble, x: Float, y: Float, now: Long): Int? =
        if (t.overAt != null) null else spots(t, now).filter { t.marks[it.mark].caughtAt == null }.map { it to hypot(it.x - x, it.y - y) }.filter { it.second < NEAR }.minByOrNull { it.second }?.first?.mark
}
