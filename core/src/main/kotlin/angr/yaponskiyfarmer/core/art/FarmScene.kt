package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Save
import kotlin.math.abs
import kotlin.math.sin

/** A picture put in its place. [lean] — how far the wind bends it (x += lean · y). */
class Placed(val sprite: Sprite, val x: Float, val y: Float, val scale: Float = 1f, val lean: Float = 0f)

/** The farm as a list of pictures from the far ones to the near ones. */
object FarmScene {
    // what has to fit on the screen
    const val LEFT = -(Balance.FIELD + Art.FRONT - Art.EDGE) * Iso.W
    const val RIGHT = -LEFT
    const val TOP = -92f
    const val BOTTOM = (Balance.FIELD + Art.FRONT) * 2 * Iso.H + Art.DEEP + 6

    fun build(s: Save, now: Long, seconds: Float): List<Placed> {
        val out = ArrayList<Placed>(90)
        out += Placed(Art.ground, 0f, 0f)
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) if (!Field.isHouse(u, v)) {
            val i = Field.index(u, v)
            out += Placed(if (s.plots[i].open) Art.paddy else Art.meadow[((u * 73 + 5) * (v * 37 + 11) shr 3) % 3], Iso.x(u + .5f, v + .5f), Iso.y(u + .5f, v + .5f))
        }
        // all that stands, by how near it is
        val stands = ArrayList<Pair<Float, Placed>>(48)
        fun stand(sprite: Sprite, u: Float, v: Float, depth: Float = u + v, scale: Float = 1f, lean: Float = 0f, up: Float = 0f) {
            stands += depth to Placed(sprite, Iso.x(u, v), Iso.y(u, v, up), scale, lean)
        }
        val wind = sin(seconds * .8f) * .012f
        val half = Balance.HOUSE / 2f
        stand(Art.house, 0f, 0f, depth = half * 2)
        stand(Art.sakura, Balance.HOUSE + .55f, -.5f, lean = wind)
        stand(Art.truck, Field.SIZE - 2.3f, -.82f, depth = Field.SIZE - 1.8f - .5f)
        stand(Art.sakura, -.5f, Field.SIZE - .1f, scale = .9f, lean = wind)
        stand(Art.bush, Field.SIZE + .1f, -.45f); stand(Art.bush, -.5f, .3f, scale = .8f)
        fun hop(phase: Float) = abs(sin(seconds * 1.7f + phase)) * 1.6f
        stand(People.figure(Person.GRANNY), -.42f, Balance.HOUSE + .35f, up = hop(0f))
        stand(People.figure(Person.DAD), -.42f, Balance.HOUSE + 1.45f, up = hop(1f))
        stand(People.figure(Person.GIRL), -.42f, Balance.HOUSE + 2.15f, up = hop(2f) * 2f)
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) {
            val p = s.plots[Field.index(u, v)]
            if (p.sownAt == null || Field.isHouse(u, v)) continue
            stand(Art.rice[Art.riceStage(Farm.growth(p, now))], u + .5f, v + .5f, lean = sin(seconds * 1.6f + u * .9f + v * .6f) * .07f)
        }
        stands.sortBy { it.first }
        stands.mapTo(out) { it.second }
        return out
    }

    /** The square under a finger: the plants stand up from the ground, so people aim a little above it. */
    fun squareAt(x: Float, y: Float): Pair<Int, Int>? = Iso.square(x, y + 5f).takeIf { (u, v) -> Field.inside(u, v) }
}
