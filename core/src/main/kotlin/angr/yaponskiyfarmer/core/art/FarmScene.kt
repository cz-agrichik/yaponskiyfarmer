package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Neighbour
import angr.yaponskiyfarmer.core.game.Neighbours
import angr.yaponskiyfarmer.core.game.Orders
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Treat
import angr.yaponskiyfarmer.core.game.Trouble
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
     * [open] — how far the roof is off, 0…1: the player looks into the house. [trouble] — what has to be tapped now. */
    fun build(s: Save, now: Long, seconds: Float, view: View, trip: Float? = null, news: Boolean = false, open: Float = 0f, trouble: Trouble? = null): List<Placed> {
        val out = ArrayList<Placed>(200)
        val lay2 = ArrayList<Placed>()      // over everything that stands
        fun lay(p: Placed) { if (view.sees(p)) out += p }
        val wind = sin(seconds * .8f) * .012f
        fun placed(t: Village.Thing) = Placed(t.sprite, Iso.x(t.u, t.v), Iso.y(t.u, t.v), t.scale, if (t.sway) wind else 0f)

        for (t in Village.flat) lay(placed(t))
        lay(Placed(Art.yard, 0f, 0f))
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) if (!Field.isHouse(u, v)) {
            val p = s.plots[Field.index(u, v)]
            lay(Placed(if (p.bed != null) (if (p.fine) Art.fineBed else Art.bed).getValue(p.bed) else if (p.open) Art.bare else Art.meadow[((u * 73 + 5) * (v * 37 + 11) shr 3) % 3], Iso.x(u + .5f, v + .5f), Iso.y(u + .5f, v + .5f)))
        }

        // all that stands, by how near it is
        val stands = ArrayList<Pair<Float, Placed>>(160)
        fun stand(p: Placed, depth: Float) { if (view.sees(p)) stands += depth to p }
        fun stand(sprite: Sprite, u: Float, v: Float, depth: Float = u + v, scale: Float = 1f, lean: Float = 0f, up: Float = 0f, alpha: Float = 1f) = stand(Placed(sprite, Iso.x(u, v), Iso.y(u, v, up), scale, lean, alpha), depth)
        for (t in Village.tall) stand(placed(t), t.deep)
        val road = ArrayList<Village.Thing>()
        road += Village.traffic(seconds)
        truck(trip, seconds, road)
        val parked = trip == null || trip >= TRIP
        for (t in road) stand(placed(t), t.deep)

        val half = Balance.HOUSE / 2f
        // the roof and the walls rise and melt away; the room is under them
        if (open > 0f) stand(Home.rooms(s.treats[Treat.TATAMI]), 0f, 0f, depth = half * 2 - .01f)
        if (open < 1f) stand(Art.house, 0f, 0f, depth = half * 2, up = open * 16f, alpha = 1f - open)
        stand(Art.sakura, Balance.HOUSE + .55f, -.5f, lean = wind)
        stand(Art.sakura, -.5f, Field.SIZE - .1f, scale = .9f, lean = wind)
        stand(Art.bush, Field.SIZE + .1f, -.45f); stand(Art.bush, -.5f, .3f, scale = .8f)
        fun hop(phase: Float) = abs(sin(seconds * 1.7f + phase)) * 1.6f
        stand(People.figure(Person.GRANNY, s.treats[Person.GRANNY.treat]), -.42f, Balance.HOUSE + .35f, up = hop(0f))
        stand(People.figure(Person.DAD, s.treats[Person.DAD.treat]), -.42f, Balance.HOUSE + 1.45f, up = hop(1f))
        stand(People.figure(Person.GIRL, s.treats[Person.GIRL.treat]), -.42f, Balance.HOUSE + 2.15f, up = hop(2f) * 2f)
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) {
            val p = s.plots[Field.index(u, v)]
            if (p.sownAt == null || p.bed == null || Field.isHouse(u, v)) continue
            val pale = if (u <= Balance.HOUSE && v <= Balance.HOUSE) 1f - open * .72f else 1f   // what grows before the house doesn't hide the room
            stand((if (p.fine) Art.finePlants else Art.plants).getValue(p.bed)[Art.stage(Farm.growth(s, p, now))], u + .5f, v + .5f, lean = sin(seconds * 1.6f + u * .9f + v * .6f) * .07f,
                alpha = pale)
            // the fine sort twinkles: three stars, each in its own time
            if (p.fine) for (k in 0..2) {
                val t = sin(seconds * 2.4f + k * 2.1f + u * 1.3f + v * 2.3f)
                if (t > -.3f) stand(Art.star, u + .5f + (k - 1) * .27f, v + .5f - (k - 1) * .27f, depth = u + v + 1.02f, scale = .4f + (t + .3f) * .75f, up = 12f + (k * 7 + u * 3) % 12, alpha = pale)
            }
        }
        // the neighbours at their places, and Natsu by her truck while it is here; over them — what they want, or that there is enough of it already
        fun mind(u: Float, v: Float, ready: Boolean, wants: Crop?) {
            val x = Iso.x(u, v); val y = Iso.y(u, v) - abs(sin(seconds * 2.2f + u)) * 4
            if (ready) lay2 += Placed(Village.bell, x, y - 64, .8f) else if (wants != null) { lay2 += Placed(Art.thought, x + 8, y - 94); lay2 += Placed(Art.icon(wants), x + 8, y - 94, .8f) }
        }
        for (n in Neighbour.entries) if (parked || n != Neighbour.NATSU) {
            val (u, v) = PLACES.getValue(n); stand(People.figure(Person.of(n)), u, v, up = hop(n.ordinal * 1.3f + 3f))
            val a = s.asks[n]?.takeIf { it.from <= now }; if (a != null) mind(u, v, Orders.ready(s, a, now), a.goods.keys.first())
        }
        if (parked) mind(PARK_U + TRUCK / 2, PARK_V, s.orders.any { Orders.ready(s, it, now) }, null)      // over the truck: there is enough for an order from the town
        // what the neighbours gave stands at the near edge
        for ((i, n) in Neighbour.entries.withIndex()) if (Neighbours.level(s, n) > 0) GIFTS[i].let { (u, v) -> stand(Art.gift(n), u, v, scale = 1.25f) }
        stands.sortBy { it.first }
        stands.mapTo(out) { it.second }
        lay2.forEach(::lay)
        trouble?.let { t -> TroubleScene.spots(t, now).forEach { it.pictures.forEach(::lay) } }
        if (news) lay(Placed(Village.bell, SCHOOL_X, SCHOOL_Y - 62 - abs(sin(seconds * 3f)) * 7))
        return out
    }

    /** The scarecrow, the postbox, the banner by the road. */
    private val GIFTS = listOf(Field.SIZE + .28f to 2.4f, -.55f to Field.SIZE - 1.35f, Field.SIZE + .28f to .35f)

    /** Kenta with his bicycle by the bus stop, Tanaka-san by her garden, Natsu by the truck. */
    val PLACES = mapOf(Neighbour.TANAKA to (3.2f to 8.5f), Neighbour.KENTA to (-5.0f to .25f), Neighbour.NATSU to (3.5f to -.25f))

    private fun near(x: Float, y: Float, u: Float, v: Float) = abs(x - Iso.x(u, v)) < 27 && y - Iso.y(u, v) in -108f..10f
    /** The one under the finger — or what they think of. [parked] — the truck stands in the yard, and Natsu with it. */
    fun neighbourAt(x: Float, y: Float, parked: Boolean = true): Neighbour? = Neighbour.entries.firstOrNull { val (u, v) = PLACES.getValue(it); near(x, y, u, v) && (parked || it != Neighbour.NATSU) }
    /** Is it the truck in the yard? */
    fun isTruck(x: Float, y: Float) = x - Iso.x(PARK_U, PARK_V) in -14f..112f && y - Iso.y(PARK_U, PARK_V) in -92f..32f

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
