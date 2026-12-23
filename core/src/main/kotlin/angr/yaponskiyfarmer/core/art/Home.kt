package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance

/**
 * The house from inside, for when the roof is off; in the same place and of the same size as Art.house. The family has only just moved in:
 * six tatami mats, bare walls and three pairs of shoes by the door. Furniture will come here as sprites of its own, over the floor.
 */
object Home {
    private const val A = .16f                       // the walls, as in Art.house
    private const val B = Balance.HOUSE - .16f
    private const val WALL = 42f
    private const val FLOOR = 7f
    private const val STEP = 1.42f                   // before it — the room, behind it — the entrance, a step lower
    private const val DOOR0 = .46f
    private const val DOOR1 = 1.54f

    val rooms: Sprite = sprite {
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
        val k = .38f; val u0 = .24f; val v0 = .23f
        // six mats, laid so that four corners never meet: it is a bad sign
        for ((x, y, along) in listOf(Triple(0, 0, true), Triple(2, 0, true), Triple(0, 1, false), Triple(1, 1, true), Triple(3, 1, false), Triple(1, 2, true)))
            mat(u0 + x * k, v0 + y * k, if (along) 2 * k else k, if (along) k else 2 * k, along)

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

    private fun SpriteBuilder.mat(u: Float, v: Float, l: Float, w: Float, along: Boolean) {
        val i = .008f
        fun part(a: Float, b: Float, c: Float, d: Float, color: Int) = poly(color, Iso.p(a, b, FLOOR), Iso.p(c, b, FLOOR), Iso.p(c, d, FLOOR), Iso.p(a, d, FLOOR))
        part(u + i, v + i, u + l - i, v + w - i, if (along) 0xD3D79B else 0xC8CD8D)
        // the weave, and the cloth edges along the long sides
        for (q in 1..3) if (along) line(0xBFC584, .8f, u + i, v + w * q / 4, FLOOR, u + l - i, v + w * q / 4, FLOOR) else line(0xB6BC79, .8f, u + l * q / 4, v + i, FLOOR, u + l * q / 4, v + w - i, FLOOR)
        val e = .035f
        if (along) { part(u + i, v + i, u + l - i, v + i + e, 0x5F7F5B); part(u + i, v + w - i - e, u + l - i, v + w - i, 0x5F7F5B) } else { part(u + i, v + i, u + i + e, v + w - i, 0x5F7F5B); part(u + l - i - e, v + i, u + l - i, v + w - i, 0x5F7F5B) }
    }
    private fun SpriteBuilder.shoe(u: Float, v: Float, l: Float, w: Float, c: Int, inside: Int) { line(0x8E897E, w, u + .01f, v + .01f, .6f, u + .01f, v + l + .01f, .6f); line(c, w, u, v, 2.6f, u, v + l, 2.6f); line(inside, w * .55f, u, v - .005f, 3.6f, u, v + l * .3f, 3.6f) }
    private fun SpriteBuilder.geta(u: Float, v: Float) { line(0x8A5A3C, 4.2f, u, v, 1.4f, u, v + .13f, 1.4f); line(0xD9A066, 4.2f, u, v, 3f, u, v + .13f, 3f); line(0xE8536F, 1.3f, u - .022f, v + .03f, 3.4f, u, v + .12f, 3.8f); line(0xE8536F, 1.3f, u + .022f, v + .03f, 3.4f, u, v + .12f, 3.8f) }
    private fun SpriteBuilder.cut(u0: Float, u1: Float, v0: Float, v1: Float) = box(u0.toDouble(), u1.toDouble(), v0.toDouble(), v1.toDouble(), 0, 11, 0x9C6B47, 0xFFF4DF, 0xECD9BB)
}
