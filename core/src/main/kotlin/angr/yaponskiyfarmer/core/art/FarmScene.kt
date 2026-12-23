package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Save
import kotlin.math.abs
import kotlin.math.sin

/** A picture put in its place. [lean] — how far the wind bends it (x += lean · y). [alpha] — how solid it is. */
class Placed(val sprite: Sprite, val x: Float, val y: Float, val scale: Float = 1f, val lean: Float = 0f, val alpha: Float = 1f)

/** The part of the picture that is on the screen: what is outside isn't drawn. */
class View(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun sees(p: Placed): Boolean { val b = p.sprite.box; return p.x + b[2] * p.scale + LEAN > left && p.x + b[0] * p.scale - LEAN < right && p.y + b[3] * p.scale > top && p.y + b[1] * p.scale < bottom }
    private companion object { const val LEAN = 8f }
}

/** The farm and the village around it as a list of pictures from the far ones to the near ones. */
object FarmScene {
    // what has to fit on the screen
    const val LEFT = -(Balance.FIELD + Art.FRONT - Art.EDGE) * Iso.W
    const val RIGHT = -LEFT
    const val TOP = -92f
    const val BOTTOM = (Balance.FIELD + Art.FRONT) * 2 * Iso.H + 6

    /** [trip] — the seconds since the truck left with an order; null — it stands in the yard. [news] — a new lesson waits at school.
     * [open] — how far the roof is off, 0…1: the player looks into the house. */
    fun build(s: Save, now: Long, seconds: Float, view: View, trip: Float? = null, news: Boolean = false, open: Float = 0f): List<Placed> {
        val out = ArrayList<Placed>(200)
        fun lay(p: Placed) { if (view.sees(p)) out += p }
        val wind = sin(seconds * .8f) * .012f
        fun placed(t: Village.Thing) = Placed(t.sprite, Iso.x(t.u, t.v), Iso.y(t.u, t.v), t.scale, if (t.sway) wind else 0f)

        for (t in Village.flat) lay(placed(t))
        lay(Placed(Art.yard, 0f, 0f))
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) if (!Field.isHouse(u, v)) {
            val p = s.plots[Field.index(u, v)]
            lay(Placed(if (p.bed != null) Art.bed.getValue(p.bed) else if (p.open) Art.bare else Art.meadow[((u * 73 + 5) * (v * 37 + 11) shr 3) % 3], Iso.x(u + .5f, v + .5f), Iso.y(u + .5f, v + .5f)))
        }

        // all that stands, by how near it is
        val stands = ArrayList<Pair<Float, Placed>>(160)
        fun stand(p: Placed, depth: Float) { if (view.sees(p)) stands += depth to p }
        fun stand(sprite: Sprite, u: Float, v: Float, depth: Float = u + v, scale: Float = 1f, lean: Float = 0f, up: Float = 0f, alpha: Float = 1f) = stand(Placed(sprite, Iso.x(u, v), Iso.y(u, v, up), scale, lean, alpha), depth)
        for (t in Village.tall) stand(placed(t), t.deep)
        val road = ArrayList<Village.Thing>()
        road += Village.traffic(seconds)
        truck(trip, seconds, road)
        for (t in road) stand(placed(t), t.deep)

        val half = Balance.HOUSE / 2f
        // the roof and the walls rise and melt away; the room is under them
        if (open > 0f) stand(Home.rooms, 0f, 0f, depth = half * 2 - .01f)
        if (open < 1f) stand(Art.house, 0f, 0f, depth = half * 2, up = open * 16f, alpha = 1f - open)
        stand(Art.sakura, Balance.HOUSE + .55f, -.5f, lean = wind)
        stand(Art.sakura, -.5f, Field.SIZE - .1f, scale = .9f, lean = wind)
        stand(Art.bush, Field.SIZE + .1f, -.45f); stand(Art.bush, -.5f, .3f, scale = .8f)
        fun hop(phase: Float) = abs(sin(seconds * 1.7f + phase)) * 1.6f
        stand(People.figure(Person.GRANNY), -.42f, Balance.HOUSE + .35f, up = hop(0f))
        stand(People.figure(Person.DAD), -.42f, Balance.HOUSE + 1.45f, up = hop(1f))
        stand(People.figure(Person.GIRL), -.42f, Balance.HOUSE + 2.15f, up = hop(2f) * 2f)
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) {
            val p = s.plots[Field.index(u, v)]
            if (p.sownAt == null || p.bed == null || Field.isHouse(u, v)) continue
            stand(Art.plants.getValue(p.bed)[Art.stage(Farm.growth(p, now))], u + .5f, v + .5f, lean = sin(seconds * 1.6f + u * .9f + v * .6f) * .07f,
                alpha = if (u <= Balance.HOUSE && v <= Balance.HOUSE) 1f - open * .72f else 1f)   // what grows before the house doesn't hide the room
        }
        stands.sortBy { it.first }
        stands.mapTo(out) { it.second }
        if (news) lay(Placed(Village.bell, SCHOOL_X, SCHOOL_Y - 62 - abs(sin(seconds * 3f)) * 7))
        return out
    }

    private const val PARK_U = Field.SIZE - 2.3f
    private const val PARK_V = -.82f
    private const val TRUCK = 1.75f
    private const val TURN = 1.5f       // seconds to get from the yard onto the road
    private const val TURN_U = 2.6f     // and how far along the road it takes
    private const val GONE = 9f         // it comes back from the other side then
    private const val FROM = 26f
    /** The whole trip, in seconds. */
    const val TRIP = GONE + (FROM + PARK_U - TURN_U) / Village.SPEED + TURN

    /** The truck: in the yard, driving off with the order or coming home. */
    private fun truck(trip: Float?, seconds: Float, out: MutableList<Village.Thing>) {
        fun ease(t: Float) = t * t * (3 - 2 * t)
        val lane = Village.LANE_THERE
        if (trip == null || trip >= TRIP) { out += Village.Thing(Art.truck, PARK_U, PARK_V, deep = PARK_U + TRUCK / 2 + PARK_V + .35f); return }
        val home = trip - (TRIP - TURN)
        val (u, v) = when {
            trip < TURN -> { val t = trip / TURN; PARK_U + TURN_U * t * t to PARK_V + (lane - PARK_V) * ease(t) }
            trip < GONE -> PARK_U + TURN_U + (trip - TURN) * Village.SPEED to lane
            home < 0 -> -FROM + (trip - GONE) * Village.SPEED to lane
            else -> { val t = home / TURN; PARK_U - TURN_U * (1 - t) * (1 - t) to lane + (PARK_V - lane) * ease(t) }
        }
        Village.drive(out, Art.truck, u, v, TRUCK, true, seconds)
    }

    /** Is the house under the finger — with its walls and the roof? */
    fun isHouse(x: Float, y: Float) = abs(x) < 86 && y in -78f + abs(x) * .45f..84f - abs(x) * .5f

    private val SCHOOL_X = Iso.x(Village.SCHOOL_U + 1.2f, Village.SCHOOL_V + .6f)
    private val SCHOOL_Y = Iso.y(Village.SCHOOL_U + 1.2f, Village.SCHOOL_V + .6f, 34f)
    /** Is the school under the finger? */
    fun isSchool(x: Float, y: Float) = abs(x - SCHOOL_X) < 80 && y - SCHOOL_Y in -75f..62f

    private val LIBRARY_X = Iso.x(Village.LIBRARY_U + .95f, Village.LIBRARY_V + .6f)
    private val LIBRARY_Y = Iso.y(Village.LIBRARY_U + .95f, Village.LIBRARY_V + .6f, 34f)
    /** Is the library — or its cat — under the finger? */
    fun isLibrary(x: Float, y: Float) = abs(x - LIBRARY_X) < 70 && y - LIBRARY_Y in -62f..72f

    /** The square under a finger: the plants stand up from the ground, so people aim a little above it. */
    fun squareAt(x: Float, y: Float): Pair<Int, Int>? = Iso.square(x, y + 5f).takeIf { (u, v) -> Field.inside(u, v) }
}
