package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance

/**
 * The house from inside, for when the roof is off; in the same place and of the same size as Art.house. The family has only just moved in:
 * six old mats, bare walls and three pairs of shoes by the door. New mats — Treat.TATAMI. Furniture will come here as sprites of its own, over the floor.
 */
object Home {
    private const val A = .16f                       // the walls, as in Art.house
    private const val B = Balance.HOUSE - .16f
    private const val WALL = 42f
    private const val FLOOR = 7f
    private const val STEP = 1.42f                   // before it — the room, behind it — the entrance, a step lower
    private const val DOOR0 = .46f
    private const val DOOR1 = 1.54f

    /** How the mats look: two shades (the light falls differently along and across), the weave, the cloth edge (null — none). */
    private class Mats(val along: Int, val across: Int, val weave: Int, val edge: Int?)
    private val old = Mats(0xD9C183, 0xCFB676, 0xBC9F5E, 0x9A8B6A)          // null: what was in the house when they moved in
    private val kinds = mapOf("edged" to Mats(0xCBDB93, 0xBFD085, 0xADC073, 0x3F7050), "ryukyu" to Mats(0xD2DD9F, 0xB2C67F, 0xA3B870, null), "washi" to Mats(0xB4C3D6, 0xA5B6CC, 0x92A5BE, 0x3F5378))

    private val floors = HashMap<String?, Sprite>()
    /** The room with the mats of a Style of Treat.TATAMI; null — the old ones, worn through. */
    fun rooms(mats: String? = null): Sprite = synchronized(floors) { floors.getOrPut(mats) { room(mats) } }
    /** The mats alone, for choosing: (0, 0) — the middle. */
    fun sample(mats: String): Sprite = sprite { val (x, y) = Iso.p(U0 + 2 * K, V0 + 1.5f * K, FLOOR); at(-x, -y) { val e = .05f; poly(0xC4935F, Iso.p(U0 - e, V0 - e, FLOOR), Iso.p(U0 + 4 * K + e, V0 - e, FLOOR), Iso.p(U0 + 4 * K + e, V0 + 3 * K + e, FLOOR), Iso.p(U0 - e, V0 + 3 * K + e, FLOOR)); mats(mats) } }

    private fun room(mats: String?): Sprite = sprite {
        val n = Balance.HOUSE
        poly(0x86BD5C, Iso.p(.02, .02), Iso.p(n - .02, .02), Iso.p(n - .02, n - .02), Iso.p(.02, n - .02))
        // the two far walls, seen from the room
        poly(0xE6D2B0, Iso.p(A, A), Iso.p(A, B), Iso.p(A, B, WALL), Iso.p(A, A, WALL))
        poly(0xF7EACF, Iso.p(A, A), Iso.p(B, A), Iso.p(B, A, WALL), Iso.p(A, A, WALL))
        fun far(u0: Float, u1: Float, h0: Float, h1: Float, c: Int) = poly(c, Iso.p(u0, A, h0), Iso.p(u1, A, h0), Iso.p(u1, A, h1), Iso.p(u0, A, h1))
        fun left(v0: Float, v1: Float, h0: Float, h1: Float, c: Int) = poly(c, Iso.p(A, v0, h0), Iso.p(A, v1, h0), Iso.p(A, v1, h1), Iso.p(A, v0, h1))
        // an empty closet behind two sliding doors
        far(.86f, 1.74f, FLOOR, 36f, 0x9C6B47); far(.89f, 1.29f, FLOOR + 1, 34f, 0xFBF6E8); far(1.31f, 1.71f, FLOOR + 1, 34f, 0xFFFBF0)
        for (u in listOf(1.24f, 1.36f)) { val (x, y) = Iso.p(u, A, 20); ellipse(0x9C6B47, x, y, 1.7, 2.1) }
        // a paper window; it is light outside
        left(.52f, 1.16f, 15f, 33f, 0x9C6B47); left(.56f, 1.12f, 17f, 31f, 0xFFF6D2)
        for (v in listOf(.70f, .84f, .98f)) line(0xC9A37C, 1f, A, v, 17f, A, v, 31f)
        line(0xC9A37C, 1f, A, .56f, 24f, A, 1.12f, 24f)
        // the posts and the beams
        for ((u, v) in listOf(A to A, B - .02f to A, A to B - .02f)) line(0x8A5A3C, 3.4f, u, v, 0f, u, v, WALL)
        line(0x8A5A3C, 3f, A, A, WALL - 1, B, A, WALL - 1); line(0x7A4E33, 3f, A, A, WALL - 1, A, B, WALL - 1)

        // the floor: boards around, the mats in the middle
        poly(0xD9AB78, Iso.p(A, A, FLOOR), Iso.p(B, A, FLOOR), Iso.p(B, B, FLOOR), Iso.p(A, B, FLOOR))
        for (i in 1..5) line(0xC4935F, 1f, A + .02f, STEP + i * .065f, FLOOR, B, STEP + i * .065f, FLOOR)
        mats(mats)

        // the entrance: a step down, a stone floor
        poly(0xBDB8AC, Iso.p(DOOR0, STEP, 1), Iso.p(DOOR1, STEP, 1), Iso.p(DOOR1, B, 1), Iso.p(DOOR0, B, 1))
        for (u in listOf(.73f, 1.0f, 1.27f)) line(0xA9A498, .9f, u, STEP, 1f, u, B, 1f)
        line(0xA9A498, .9f, DOOR0, 1.63f, 1f, DOOR1, 1.63f, 1f)
        poly(0xA87448, Iso.p(DOOR0, STEP, 1), Iso.p(DOOR1, STEP, 1), Iso.p(DOOR1, STEP, FLOOR), Iso.p(DOOR0, STEP, FLOOR))
        poly(0x8F6140, Iso.p(DOOR0, STEP, 1), Iso.p(DOOR0, B, 1), Iso.p(DOOR0, B, FLOOR), Iso.p(DOOR0, STEP, FLOOR))
        // dad's, grandma's, daughter's; the toes to the door, as it should be
        for (d in listOf(-.066f, .066f)) shoe(.66f + d, 1.52f, .15f, 4.8f, 0x4D566E, 0x20242F)
        for (d in listOf(-.06f, .06f)) geta(.95f + d, 1.52f)
        for (d in listOf(-.054f, .054f)) { shoe(1.22f + d, 1.53f, .09f, 4.1f, 0xE8536F, 0x8E2F45); line(0xFFFFFF, 1.2f, 1.22f + d, 1.6f, 3.4f, 1.22f + d, 1.62f, 3.4f) }

        // what is left of the near walls: cut low, so that they don't hide the room
        cut(B - .07f, B, A, B - .07f); cut(A, DOOR0, B - .07f, B); cut(DOOR1, B, B - .07f, B)
        val g = B + .13f                                                        // the veranda, as it is outside
        poly(0xC58F60, Iso.p(.3, B, 5), Iso.p(1.7, B, 5), Iso.p(1.7, g, 5), Iso.p(.3, g, 5))
        poly(0xA87448, Iso.p(.3, g, 5), Iso.p(1.7, g, 5), Iso.p(1.7, g, 1), Iso.p(.3, g, 1))
        poly(0x93643D, Iso.p(1.7, g, 5), Iso.p(1.7, B, 5), Iso.p(1.7, B, 1), Iso.p(1.7, g, 1))
    }

    private fun SpriteBuilder.line(c: Int, w: Float, u0: Float, v0: Float, h0: Float, u1: Float, v1: Float, h1: Float) { val (x, y) = Iso.p(u0, v0, h0); val (z, t) = Iso.p(u1, v1, h1); stroke(c, w, "M$x ${y}L$z $t") }

    private const val K = .38f                       // half a mat
    private const val U0 = .24f
    private const val V0 = .23f
    private fun SpriteBuilder.mats(style: String?) {
        val m = if (style == null) old else kinds.getValue(style)
        // the ryukyu ones are halves, each turned across the next one
        if (m.edge == null) { for (y in 0..2) for (x in 0..3) mat(U0 + x * K, V0 + y * K, K, K, (x + y) % 2 == 0, m); return }
        // six mats, laid so that four corners never meet: it is a bad sign
        for ((x, y, along) in listOf(Triple(0, 0, true), Triple(2, 0, true), Triple(0, 1, false), Triple(1, 1, true), Triple(3, 1, false), Triple(1, 2, true)))
            mat(U0 + x * K, V0 + y * K, if (along) 2 * K else K, if (along) K else 2 * K, along, m)
        if (style != null) return
        // worn through where one walks most: a pale path from the door, two holes with the straw out of them
        fun spot(u: Float, v: Float, r: Float, c: Int, a: Float) { val (x, y) = Iso.p(u, v, FLOOR); ellipse(c, x, y, r * Iso.W, r * Iso.H, alpha = a) }
        spot(.98f, 1.1f, .30f, 0xEBD9A8, .55f); spot(.9f, .72f, .24f, 0xEBD9A8, .5f); spot(1.5f, .5f, .13f, 0xA98C50, .35f)
        for ((u, v, r) in listOf(Triple(1.12f, 1.02f, .085f), Triple(.52f, .56f, .06f))) {
            spot(u, v, r, 0x8F7038, 1f); spot(u + .01f, v + .01f, r * .62f, 0x6E5428, 1f)
            for ((a, b) in listOf(-.10f to .02f, -.03f to -.10f, .09f to -.05f, .10f to .05f, 0f to .11f)) line(0xE9D49A, 1.1f, u + a * r * 8, v + b * r * 8, FLOOR, u + a * r * 13, v + b * r * 13, FLOOR + 1)
        }
    }
    private fun SpriteBuilder.mat(u: Float, v: Float, l: Float, w: Float, along: Boolean, m: Mats) {
        val i = .008f
        fun part(a: Float, b: Float, c: Float, d: Float, color: Int) = poly(color, Iso.p(a, b, FLOOR), Iso.p(c, b, FLOOR), Iso.p(c, d, FLOOR), Iso.p(a, d, FLOOR))
        part(u + i, v + i, u + l - i, v + w - i, if (along) m.along else m.across)
        // the weave, and the cloth edges along the long sides
        for (q in 1..3) if (along) line(m.weave, .8f, u + i, v + w * q / 4, FLOOR, u + l - i, v + w * q / 4, FLOOR) else line(m.weave, .8f, u + l * q / 4, v + i, FLOOR, u + l * q / 4, v + w - i, FLOOR)
        val c = m.edge ?: return
        val e = .035f
        if (along) { part(u + i, v + i, u + l - i, v + i + e, c); part(u + i, v + w - i - e, u + l - i, v + w - i, c) } else { part(u + i, v + i, u + i + e, v + w - i, c); part(u + l - i - e, v + i, u + l - i, v + w - i, c) }
    }
    private fun SpriteBuilder.shoe(u: Float, v: Float, l: Float, w: Float, c: Int, inside: Int) { line(0x8E897E, w, u + .01f, v + .01f, .6f, u + .01f, v + l + .01f, .6f); line(c, w, u, v, 2.6f, u, v + l, 2.6f); line(inside, w * .55f, u, v - .005f, 3.6f, u, v + l * .3f, 3.6f) }
    private fun SpriteBuilder.geta(u: Float, v: Float) { line(0x8A5A3C, 4.2f, u, v, 1.4f, u, v + .13f, 1.4f); line(0xD9A066, 4.2f, u, v, 3f, u, v + .13f, 3f); line(0xE8536F, 1.3f, u - .022f, v + .03f, 3.4f, u, v + .12f, 3.8f); line(0xE8536F, 1.3f, u + .022f, v + .03f, 3.4f, u, v + .12f, 3.8f) }
    private fun SpriteBuilder.cut(u0: Float, u1: Float, v0: Float, v1: Float) = box(u0.toDouble(), u1.toDouble(), v0.toDouble(), v1.toDouble(), 0, 11, 0x9C6B47, 0xFFF4DF, 0xECD9BB)
}
