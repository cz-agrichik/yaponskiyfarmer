package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.school.Teacher
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** What lies and stands around the farm; drawn once, never changes. Stand-ins, as everything in Art. */
object Village {
    /** The ground under everything: the app fills the screen with it. */
    const val GRASS = 0xA9D77C

    /** The dirt road runs along the far right side of the field; cars keep to the left, as they do in Japan. */
    const val ROAD0 = -2.85f
    const val ROAD1 = -1.1f
    const val LANE_THERE = -2.7f      // towards the right edge of the screen (+u)
    const val LANE_BACK = -1.92f      // towards the left one
    private const val STREAM = -3.7f  // the stream runs across, under a little bridge
    private const val STREAM_W = 1.15f

    /** A thing on the ground at (u, v); [deep] — how near it is for the order of drawing; [sway] — the wind moves it. */
    class Thing(val sprite: Sprite, val u: Float, val v: Float, val deep: Float = u + v, val scale: Float = 1f, val sway: Boolean = false)

    // ---------------------------------------------------------------- flat

    private const val PIECE = 6
    private const val JOIN = 1.006f   // a piece goes a little under the next one: no seams
    /** A piece of the road, PIECE squares long; the edges repeat, so the pieces join. */
    private val road = sprite {
        fun line(v: Float, amp: Float, phase: Float) = (0..PIECE * 4).map { i -> Iso.p(i / 4f * JOIN, v + amp * sin(i / 4f / PIECE * 4 * PI.toFloat() + phase) + amp * .6f * sin(i / 4f / PIECE * 10 * PI.toFloat() + phase)) }
        val w = ROAD1 - ROAD0
        poly(0x93C466, *(line(-.12f, .06f, 0f) + line(w + .12f, .06f, 1f).reversed()).toTypedArray())
        poly(0xDDBE8E, *(line(0f, .05f, 0f) + line(w, .05f, 1f).reversed()).toTypedArray())
        poly(0xE5CB9F, *(line(w / 2 - .2f, .05f, 1f) + line(w / 2 + .2f, .05f, 0f).reversed()).toTypedArray())
        for (v in listOf(.26f, .66f, w - .66f, w - .26f)) poly(0xD3B282, *(line(v - .06f, .02f, 2f) + line(v + .06f, .025f, 3f).reversed()).toTypedArray())
        for ((u, v) in listOf(.6f to .86f, 1.9f to .9f, 2.7f to .84f, 4.1f to .92f, 5.2f to .86f)) { val (x, y) = Iso.p(u, v); stroke(0x9DC46C, 2, "M$x ${y}q-2-3-3-6M$x ${y}q1-4 2-6M${x + 7} ${y + 3}q-1-3-2-5M${x + 7} ${y + 3}q2-3 3-5") }
        for ((u, v) in listOf(.9f to .12f, 3.3f to 1.62f, 4.7f to .1f, 2.2f to .5f)) { val (x, y) = Iso.p(u, v); ellipse(0xEAD5B0, x, y, 2.6, 1.6) }
    }

    private val stream = sprite {
        fun line(u: Float, amp: Float) = (0..PIECE * 4).map { i -> Iso.p(u + amp * sin(i / 4f / PIECE * 2 * PI.toFloat()), i / 4f * JOIN) }
        poly(0x8FC062, *(line(-.14f, .1f) + line(STREAM_W + .14f, .1f).reversed()).toTypedArray())
        poly(0xC9B78A, *(line(-.04f, .1f) + line(STREAM_W + .04f, .1f).reversed()).toTypedArray())
        poly(0x8FD0E4, *(line(.06f, .1f) + line(STREAM_W - .06f, .1f).reversed()).toTypedArray())
        for ((u, v) in listOf(.35f to .5f, .75f to 1.7f, .45f to 3.1f, .8f to 4.2f, .4f to 5.3f)) { val (x, y) = Iso.p(u, v); stroke(0xD6F1F8, 1.8, "M$x ${y}q-5 1-9 4.5") }
        for ((u, v) in listOf(-.02f to 1.2f, 1.18f to 2.6f, 0f to 4.6f)) { val (x, y) = Iso.p(u, v); ellipse(0xAEB6B0, x, y, 6, 4); ellipse(0xD2D8D3, x - 1, y - 1.4f, 4, 2.2) }
    }

    /** A neighbour's paddy, 3 × 3 squares. */
    private val fields: List<Sprite> = listOf(0x86CBE0 to 0x7CCB6B, 0x7DB95A to 0x9BD26E, 0xB79A45 to 0xF0CB55).map { (ground, green) ->
        sprite {
            poly(0x93C466, Iso.p(-.08, -.08), Iso.p(3.08, -.08), Iso.p(3.08, 3.08), Iso.p(-.08, 3.08)); poly(0xA8855F, Iso.p(.05, .05), Iso.p(2.95, .05), Iso.p(2.95, 2.95), Iso.p(.05, 2.95))
            poly(ground, Iso.p(.14, .16), Iso.p(2.88, .16), Iso.p(2.88, 2.9), Iso.p(.14, 2.9))
            stroke(green, 2.4, buildString { for (r in 0..10) for (c in 0..10) { val (x, y) = Iso.p(.3f + r * .24f, .32f + c * .24f); append("M$x ${y}v-6M$x ${y}q-1-3-3-5M$x ${y}q1-3 3-5") } })
        }
    }
    /** Rows of vegetables, 3 × 2 squares. */
    private val garden = sprite {
        poly(0xA97C58, Iso.p(0, 0), Iso.p(3, 0), Iso.p(3, 2), Iso.p(0, 2))
        for (r in 0..4) { poly(0xC19468, Iso.p(.1, .12 + r * .4), Iso.p(2.9, .12 + r * .4), Iso.p(2.9, .32 + r * .4), Iso.p(.1, .32 + r * .4)); ellipses(0x5DAE58, (0..9).map { c -> val (x, y) = Iso.p(.25f + c * .28f, .22f + r * .4f, 3f); floatArrayOf(x, y, 5.4f, 4.2f) }); ellipses(0x8FD274, (0..9).map { c -> val (x, y) = Iso.p(.25f + c * .28f, .22f + r * .4f, 5f); floatArrayOf(x - 1, y, 2.8f, 2f) }) }
    }

    private val tuft = sprite { stroke(0x8CC25F, 2.2, "M0 0q-3-5-3-9M0 0q0-6 1-11M0 0q3-4 5-8M9 3q-2-4-2-7M9 3q2-3 3-6") }
    private val blossoms: List<Sprite> = listOf(0xFFFFFF, 0xFFD6E2, 0xFFE27A).map { c ->
        sprite { ellipses(c, listOf(0f to 0f, 10f to 4f, -8f to 5f).flatMap { (x, y) -> listOf(-2.6f to -.4f, 2.6f to -.4f, 0f to 1.8f, 0f to -2.4f).map { (a, b) -> floatArrayOf(x + a, y + b, 1.9f, 1.7f) } }); ellipses(0xF5B83D, listOf(floatArrayOf(0f, 0f, 1.4f, 1.3f), floatArrayOf(10f, 4f, 1.4f, 1.3f), floatArrayOf(-8f, 5f, 1.4f, 1.3f))) }
    }
    private val patch = sprite { fill(0x9FD072, "M-60 0Q-50-22-8-20Q46-24 58-2Q50 20 4 20Q-48 22-60 0Z") }

    // ---------------------------------------------------------------- standing

    /** A clump of wood seen from above and aside; the three kinds. */
    private val groves: List<Sprite> = List(3) { k ->
        val r = Random(k * 31 + 5)
        sprite {
            ellipse(0x86B85C, 0, 4, 66, 26)
            val crowns = List(7) { i -> floatArrayOf(-48f + i * 16f + r.nextFloat() * 8 - 4, -22f - r.nextFloat() * 26 + (if (i % 2 == 0) 10 else -8), 20f + r.nextFloat() * 8, 18f + r.nextFloat() * 6) }
            ellipses(0x3F8656, crowns.map { floatArrayOf(it[0], it[1] + 9, it[2], it[3]) })
            ellipses(0x559F5D, crowns)
            ellipses(0x74B968, crowns.map { floatArrayOf(it[0] - 5, it[1] - 6, it[2] * .6f, it[3] * .55f) })
            ellipses(0x94CF7B, crowns.filterIndexed { i, _ -> i % 2 == 0 }.map { floatArrayOf(it[0] - 8, it[1] - 10, it[2] * .28f, it[3] * .22f) })
        }
    }
    private val cedar = sprite {
        ellipse(0x86B85C, 0, 1, 15, 6); stroke(0x7A5642, 5, "M0 0V-14")
        fill(0x3B7F58, "M0-84Q8-64 11-58H6Q12-42 16-36H9Q17-20 20-10Q0-2-20-10Q-17-20-9-36H-16Q-12-42-6-58H-11Q-8-64 0-84Z")
        fill(0x579E66, "M0-84Q3-70 2-58H-5Q-2-46-2-36H-9Q-5-20-7-7Q-14-8-20-10Q-17-20-9-36H-16Q-12-42-6-58H-11Q-8-64 0-84Z")
    }
    private val tree = sprite {
        ellipse(0x8ABD5F, 0, 1, 22, 8); fill(0x80583F, "M-4 0L-3-28H3L4 0Z")
        ellipses(0x4C985A, listOf(floatArrayOf(-13f, -34f, 15f, 13f), floatArrayOf(13f, -34f, 15f, 13f), floatArrayOf(0f, -48f, 18f, 16f)))
        ellipses(0x70B866, listOf(floatArrayOf(-14f, -39f, 10f, 8f), floatArrayOf(-3f, -53f, 13f, 10f), floatArrayOf(12f, -40f, 8f, 6f)))
        ellipses(0x95D07C, listOf(floatArrayOf(-7f, -57f, 5f, 3.4f), floatArrayOf(-18f, -42f, 3.6f, 2.6f)))
    }

    private const val POLE_STEP = 5f
    /** A wooden pole with the wires to the next one: no Japanese road is without them. */
    private val pole = sprite {
        ellipse(0x93C466, 0, 0, 7, 3); stroke(0x7D6350, 4.4, "M0 0V-104"); stroke(0x9B7E68, 1.6, "M-1 0V-104")
        stroke(0x6B5444, 3.4, "M-11-101.5L11-90.5M-9-90.5L9-81.5"); ellipse(0x9FAAA6, 5, -72, 5, 7); ellipse(0xC3CCC8, 4, -73, 2.4, 5)
        val (dx, dy) = Iso.p(POLE_STEP, 0)
        for ((x, y) in listOf(-11f to -103f, 11f to -92f, 8f to -83f)) stroke(0x6E7A78, 1.1, "M$x ${y}Q${x + dx / 2} ${y + dy / 2 + 18} ${x + dx} ${y + dy}")
    }

    private val bridge = sprite {   // the far rail; the near one is separate: a car goes between them
        rail(ROAD0 - .1f)
    }
    private val bridgeNear = sprite { rail(ROAD1 + .06f) }
    private fun SpriteBuilder.rail(v: Float) {
        box(-.12, STREAM_W + .12, v - .05, v + .08, -3, 8, 0xD9DDD6, 0xB4BBB4, 0x99A19B)
        for (u in listOf(-.12, STREAM_W - .06)) box(u, u + .18, v - .08, v + .11, -3, 14, 0xE6E9E3, 0xC2C9C2, 0xA6AEA8)
    }

    private val busStop = sprite {
        ellipse(0x93C466, 0, 1, 12, 5); ellipse(0x9AA39E, 0, 0, 7, 3.4); stroke(0xE9ECE8, 3, "M0-1V-44")
        ellipse(0xE8536F, 0, -50, 11.5); ellipse(0xFFFDF6, 0, -50, 9); fill(0x4E86B8, "M-9-53H9V-47H-9Z"); fill(0xFFFDF6, "M-8-37H8V-19H-8Z"); stroke(0xB9C6CC, 1.3, "M-5-33H5M-5-29H5M-5-25H2")
        at(26, 11) { stroke(0x7A5642, 3, "M-9 0V-7M11 10V3"); fill(0xC58F60, "M-13-9L-5-13L17-2L9 2Z"); fill(0x9F6E47, "M-13-9L9 2V5L-13-6Z") }
    }
    /** A stone guardian of travellers in a red bib. */
    private val stone = sprite {
        ellipse(0x93C466, 0, 1, 12, 5); fill(0xA9B1AC, "M-9 1V-4H9V1Q0 5-9 1Z"); fill(0xC4CBC6, "M-6-3Q-7-16 0-16Q7-16 6-3Q0-1-6-3Z"); ellipse(0xD3D9D4, 0, -19, 5.6)
        fill(0xE8536F, "M-5.4-15Q0-11 5.4-15Q6-8 0-7Q-6-8-5.4-15Z"); stroke(0x808A84, 1, "M-3-19.5h2M1-19.5h2M-1-16.6h2")
    }
    private val scarecrow = sprite {
        stroke(0x8F6A48, 3, "M0 0V-30M-15-24H15"); fill(0x5F82A6, "M-13-27H13V-20H6V-9H-6V-20H-13Z"); stroke(0xDCE8F2, 1, "M-9-23.5H9M-6-15H6"); ellipse(0xFFE9CF, 0, -33, 5.6); fill(0xE2B95E, "M-10-34Q0-37 10-34L0-43Z"); stroke(0x5B4540, 1, "M-2.4-32.6h.6M2-32.6h.6")
    }
    /** A gate to a shrine at the edge of the wood; it looks down to the road. */
    private val gate = sprite {
        for (i in 0..3) { val y = 6f + i * 5; fill(if (i % 2 == 0) 0xC9CFC9 else 0xB5BCB6, "M${-26 - i * 2} ${y - 9}L${-20 - i * 2} ${y - 12}L${10 - i * 2} ${y + 3}L${4 - i * 2} ${y + 6}Z") }
        stroke(0xC23B3B, 6, "M-20-4V-50M14 13V-33"); stroke(0xDE5548, 2.4, "M-21-4V-50M13 13V-33")
        fill(0x3E4650, "M-32-64L26-35V-30L-32-59Z"); fill(0xDE5548, "M-31-59L25-31V-26L-31-54Z"); fill(0xC23B3B, "M-24-47L18-26V-22L-24-43Z")
    }
    private val neighbours = sprite {
        box(.0, 1.7, .0, 1.2, 0, 30, 0xF6EAD2, 0xFBF1DD, 0xE4D2B2)
        side(0x8A5A3C, .55, 1.2, 1.2, 0, 23); side(0xFFFDF4, .6, 1.15, 1.2, 2, 21); face(0xFFE39A, 1.7, .4, .85, 12, 23)
        val e = -.14; val f = 1.84; val g = 1.34
        val a = Iso.p(e, e, 29); val b = Iso.p(f, e, 29); val c = Iso.p(f, g, 29); val d = Iso.p(e, g, 29); val r0 = Iso.p(.15, .6, 56); val r1 = Iso.p(1.55, .6, 56)
        poly(0x6F4A3A, a, b, r1, r0); poly(0x8C5C46, a, d, r0); poly(0xA97058, d, c, r1, r0); poly(0x8F5B46, b, c, r1); stroke(0x5E3E31, 4.4, "M${r0.first} ${r0.second}L${r1.first} ${r1.second}")
    }

    // ---------------------------------------------------------------- the school

    const val SCHOOL_U = -2.3f
    const val SCHOOL_V = -5.2f
    private const val SCHOOL_L = 2.4
    private const val SCHOOL_W = 1.25
    private val SCHOOL_V1 = SCHOOL_V + SCHOOL_W.toFloat()
    private val schoolYard = sprite { poly(0xE6D3A8, Iso.p(0, 0), Iso.p(3, 0), Iso.p(3, 3.05), Iso.p(0, 3.05)); poly(0xDDBE8E, Iso.p(1.05, 2.6), Iso.p(1.75, 2.6), Iso.p(1.75, 4.0), Iso.p(1.05, 4.0)) }
    /** An old wooden village school with a clock. */
    private val school = sprite {
        val l = SCHOOL_L; val w = SCHOOL_W
        box(.0, l, .0, w, 0, 34, 0xEBD3AC, 0xFFF4DF, 0xEAD7B6)
        side(0xC68F60, .0, l, w, 0, 9); face(0xA9744A, l, .0, w, 0, 9)
        for (i in listOf(0, 1, 3, 4)) { val u = .13 + i * .46; side(0x8A5A3C, u, u + .34, w, 13, 29); side(0xBFE3F0, u + .03, u + .155, w, 15, 27); side(0xBFE3F0, u + .185, u + .31, w, 15, 27) }
        side(0x8A5A3C, .98, 1.42, w, 0, 27); side(0xE8B87E, 1.02, 1.19, w, 0, 24); side(0xE8B87E, 1.21, 1.38, w, 0, 24)
        face(0x8A5A3C, l, .3, .95, 13, 29); face(0xFFE39A, l, .34, .61, 15, 27); face(0xFFE39A, l, .64, .91, 15, 27)
        val e = -.13; val f = l + .13; val g = w + .15
        val a = Iso.p(e, e, 33); val b = Iso.p(f, e, 33); val c = Iso.p(f, g, 33); val d = Iso.p(e, g, 33); val r0 = Iso.p(.2, w / 2, 60); val r1 = Iso.p(l - .2, w / 2, 60)
        poly(0x7E3F40, a, b, r1, r0); poly(0x9A4F4C, a, d, r0); poly(0xC96A5F, d, c, r1, r0); poly(0xA85750, b, c, r1); stroke(0x7A3B3C, 4.4, "M${r0.first} ${r0.second}L${r1.first} ${r1.second}")
        for (i in 1..6) { val t = i / 7f; val p = Pair(d.first + (c.first - d.first) * t, d.second + (c.second - d.second) * t); val q = Pair(r0.first + (r1.first - r0.first) * t, r0.second + (r1.second - r0.second) * t); stroke(0xB65C53, 1.4, "M${p.first} ${p.second}L${q.first} ${q.second}") }
        // the turret with the clock
        box(.95, 1.45, .4, .9, 52, 74, 0xEBD3AC, 0xFFF4DF, 0xEAD7B6)
        val t = Iso.p(1.2, .65, 92); val k = listOf(Iso.p(.86, .31, 74), Iso.p(1.54, .31, 74), Iso.p(1.54, .99, 74), Iso.p(.86, .99, 74))
        poly(0xC96A5F, k[3], k[2], t); poly(0xA85750, k[1], k[2], t)
        val (x, y) = Iso.p(1.2, .9, 64); ellipse(0x8A5A3C, x, y, 6.6, 7.4); ellipse(0xFFFDF6, x, y, 5.2, 6); stroke(0x4A3B52, 1.4, "M$x ${y - 4}V${y}L${x + 3} ${y + 2}")
    }
    /** A new lesson is waiting: hops over the school. */
    val bell = sprite { fill(0xFFFFFF, "M-15-30Q-15-42 0-42Q15-42 15-30V-20Q15-9 4-9L0-1L-4-9Q-15-9-15-20Z"); fill(0xF2668B, "M-3-36H3L2-21H-2Z"); ellipse(0xF2668B, 0, -15.6, 2.6) }

    // ---------------------------------------------------------------- the library

    // on the near side: over the road it would be behind the panels of the screen
    const val LIBRARY_U = 8.25f
    private const val SHRINE_U = 8.35f
    private const val SHRINE_V = 3.0f
    const val LIBRARY_V = 8.45f
    private const val LIBRARY_L = 1.9
    private const val LIBRARY_W = 1.2
    private val libraryYard = sprite {
        poly(0x93C466, Iso.p(-.07, -.07), Iso.p(2.67, -.07), Iso.p(2.67, 2.67), Iso.p(-.07, 2.67)); poly(0xE6D3A8, Iso.p(0, 0), Iso.p(2.6, 0), Iso.p(2.6, 2.6), Iso.p(0, 2.6))
        for ((u, v) in listOf(1.2f to 1.75f, 1.12f to 2.1f, 1.22f to 2.45f, 1.14f to 2.85f, 1.24f to 3.25f)) { val (x, y) = Iso.p(u, v); ellipse(0xB5B9B0, x, y + 1, 10, 5.4); ellipse(0xD3D6CC, x, y, 10, 5.2) }
    }
    /** An old white storehouse, a kura: thick walls, tiles at the foot, a curtain with the sign «book» over the door. */
    private val library = sprite {
        val l = LIBRARY_L; val w = LIBRARY_W
        box(.0, l, .0, w, 0, 46, 0xE9E2D6, 0xFFFDF6, 0xE8E0D2)
        side(0x56627A, .0, l, w, 0, 15); face(0x47526A, l, .0, w, 0, 15)
        // the tiles at the foot, with white seams
        for (i in 0..9) { val u = i * l / 10; val n = l / 10; for ((p, q) in listOf(0 to 15, 15 to 0)) { val a = Iso.p(u, w, p); val b = Iso.p(u + n, w, q); stroke(0xEDEFF3, 1.1, "M${a.first} ${a.second}L${b.first} ${b.second}") } }
        for (i in 0..5) { val v = i * w / 6; val n = w / 6; for ((p, q) in listOf(0 to 15, 15 to 0)) { val a = Iso.p(l, v, p); val b = Iso.p(l, v + n, q); stroke(0xCDD3DE, 1.1, "M${a.first} ${a.second}L${b.first} ${b.second}") } }
        // the door, the light behind it, the curtain with 本
        side(0x6B4A34, .62, 1.28, w, 0, 33); side(0xFFE3A0, .67, 1.23, w, 0, 31); side(0xD9A66B, .67, .8, w, 0, 31); side(0xD9A66B, 1.1, 1.23, w, 0, 31)
        side(0x33548A, .6, .94, w, 17, 34); side(0x3C6099, .96, 1.3, w, 17, 34)
        val mark = Iso.p(.95, w, 26); at(mark.first, mark.second) { stroke(0xFFFFFF, 1.7, "M-5-4.4L5 .6M0-6.4V6.4M0-2Q-2 1.4-5 1M0-2Q2 3.4 5 5.4M-2.4 2.4L2.4 4.8") }
        // little windows under the roof
        side(0x6B4A34, .16, .44, w, 24, 37); side(0xBFE3F0, .19, .41, w, 26, 35); side(0x6B4A34, 1.46, 1.74, w, 24, 37); side(0xBFE3F0, 1.49, 1.71, w, 26, 35)
        face(0x6B4A34, l, .42, .8, 24, 38); face(0xFFE39A, l, .46, .76, 26, 36)
        val e = -.14; val f = l + .14; val g = w + .16
        val a = Iso.p(e, e, 45); val b = Iso.p(f, e, 45); val c = Iso.p(f, g, 45); val d = Iso.p(e, g, 45); val r0 = Iso.p(e, w / 2, 72); val r1 = Iso.p(f, w / 2, 72)
        face(0xF4EDE0, l, .0, w, 44, 46); poly(0xE8E0D2, Iso.p(l, .0, 45), Iso.p(l, w, 45), Iso.p(l, w / 2, 70))
        poly(0x3D4452, a, b, r1, r0); poly(0x5F6879, d, c, r1, r0)
        for (i in 1..9) { val t = i / 10f; val p = Pair(d.first + (c.first - d.first) * t, d.second + (c.second - d.second) * t); val q = Pair(r0.first + (r1.first - r0.first) * t, r0.second + (r1.second - r0.second) * t); stroke(0x4F5768, 1.4, "M${p.first} ${p.second}L${q.first} ${q.second}") }
        stroke(0xFDFBF4, 2.4, "M${d.first} ${d.second}L${c.first} ${c.second}L${r1.first} ${r1.second}"); stroke(0x3D4452, 5, "M${r0.first} ${r0.second}L${r1.first} ${r1.second}")
    }

    // ---------------------------------------------------------------- the cars

    /** A small car, 1.45 squares long; (0, 0) — its far corner. [there] — it goes along +u and shows its front, otherwise its back. */
    private fun car(top: Int, left: Int, right: Int, there: Boolean) = sprite {
        shade(1.45)
        wheels(.32, 1.13)
        box(.0, 1.45, .0, .66, 6, 20, top, left, right)
        val u0 = if (there) .06 else .32; val u1 = if (there) 1.12 else 1.4
        box(u0, u1, .05, .61, 20, 37, top, left, right)
        side(0x4D6F86, u0 + .08, (u0 + u1) / 2 - .03, .61, 22, 34); side(0x4D6F86, (u0 + u1) / 2 + .03, u1 - .08, .61, 22, 34)
        face(0x5D8299, u1, .11, .55, 22, 34)
        lamps(1.45, .1, .56, 14, there)
        face(0xF4F4EE, 1.45, .24, .42, 8, 12)
    }
    private val bus = listOf(true, false).map { there ->
        sprite {
            shade(2.9)
            wheels(.55, 2.3)
            box(.0, 2.9, .0, .74, 7, 54, 0xFFF9E8, 0xFFF1D2, 0xEBDAB4)
            side(0xD9574F, .0, 2.9, .74, 18, 26); face(0xBD463F, 2.9, .0, .74, 18, 26)
            for (i in 0..4) side(0x5B8199, .12 + i * .55, .56 + i * .55, .74, 30, 45)
            if (there) face(0x6E98B0, 2.9, .07, .67, 28, 46) else face(0x6E98B0, 2.9, .16, .58, 32, 45)
            if (there) face(0xFFFDF6, 2.9, .2, .54, 48, 53)
            lamps(2.9, .1, .64, 13, there)
        }
    }
    private fun SpriteBuilder.shade(l: Double) = poly(0x7C6A4A, Iso.p(-.03, .06), Iso.p(l + .04, .06), Iso.p(l + .04, .8), Iso.p(-.03, .8), alpha = .3f)
    private fun SpriteBuilder.wheels(vararg at: Double) { for (u in at) { val (x, y) = Iso.p(u, .69, 6); ellipse(0x3A3A44, x, y, 6.4, 7.2); ellipse(0xDDDDDD, x, y, 2.8, 3.2) } }
    private fun SpriteBuilder.lamps(u: Double, v0: Double, v1: Double, h: Int, there: Boolean) { for (v in listOf(v0, v1)) { val (x, y) = Iso.p(u, v, h); ellipse(if (there) 0xFFF1A8 else 0xE8384F, x, y, 2.3, 2.7) } }

    private val paints = listOf(intArrayOf(0xF7A9BC, 0xEE8FA6, 0xD97890), intArrayOf(0xA7DCEB, 0x86C6DA, 0x6CAEC4), intArrayOf(0xFFE79A, 0xF6D272, 0xDDB755), intArrayOf(0xFFFFFF, 0xEDF1EF, 0xD3DAD7), intArrayOf(0xBFE3A2, 0xA2D083, 0x86B669))
    private val cars = paints.map { (t, l, r) -> listOf(car(t, l, r, true), car(t, l, r, false)) }
    private val puff = sprite { ellipses(0xF3E3C4, listOf(floatArrayOf(0f, 0f, 8f, 5f), floatArrayOf(6f, -4f, 6f, 5f), floatArrayOf(-6f, -3f, 5f, 4f)), alpha = .55f) }

    /** How far the road is alive to both sides. */
    private const val FAR = 27f
    const val SPEED = 4.2f            // squares a second; one for all, so that nobody runs into anybody

    /** Who is on the road at this second. There and back, in turn; not every turn has a car. */
    fun traffic(seconds: Float): List<Thing> = buildList {
        for (there in listOf(true, false)) {
            val turn = if (there) 14f else 17f
            val t = seconds + if (there) 5f else 12f
            val n = (t / turn).toInt()
            val r = Random(n * 2 + if (there) 0 else 1)
            if (r.nextInt(5) == 0) continue
            val way = (t - n * turn) * SPEED - FAR
            if (way > FAR) continue
            val isBus = r.nextInt(5) == 0
            val sprite = if (isBus) bus[if (there) 0 else 1] else cars[r.nextInt(cars.size)][if (there) 0 else 1]
            drive(this, sprite, if (there) way else -way, if (there) LANE_THERE else LANE_BACK, if (isBus) 2.9f else 1.45f, there, seconds)
        }
    }
    /** A car at u with the dust behind it. */
    fun drive(out: MutableList<Thing>, car: Sprite, u: Float, v: Float, long: Float, there: Boolean, seconds: Float) {
        for (i in 0..2) {
            val age = (seconds * 1.6f + i / 3f) % 1f
            val back = .15f + age * 1.1f
            out += Thing(puff, if (there) u - back else u + long + back, v + .35f, scale = .35f + age * .75f, deep = u + v + if (there) -.2f else long + .6f)
        }
        out += Thing(car, u, v + sin(seconds * 21f) * .004f, deep = u + long / 2 + v + .35f)
    }

    // ---------------------------------------------------------------- where everything is

    /** Lies on the ground, from the first to the last. */
    val flat: List<Thing>
    /** Stands on it. */
    val tall: List<Thing>

    init {
        val low = ArrayList<Thing>(); val high = ArrayList<Thing>()
        val r = Random(11)
        for (u in -30..36 step 5) for (v in -30..36 step 5) if (r.nextInt(3) == 0) low += Thing(patch, u + r.nextFloat() * 4, v + r.nextFloat() * 4, scale = 1f + r.nextFloat())
        for (v in -24..30 step PIECE) low += Thing(stream, STREAM, v.toFloat())
        for (u in -30..30 step PIECE) low += Thing(road, u.toFloat(), ROAD0)
        high += Thing(bridge, STREAM, 0f, deep = STREAM + ROAD0); high += Thing(bridgeNear, STREAM, 0f, deep = STREAM + ROAD1 + 1.4f)
        for (i in -6..6) high += Thing(pole, i * POLE_STEP + .9f, ROAD0 - .35f)

        // the neighbours: over the road and beyond the stream
        val taken = ArrayList<FloatArray>()
        fun put(sprite: Sprite, u: Float, v: Float, w: Float, d: Float) { low += Thing(sprite, u, v); taken += floatArrayOf(u, v, u + w, v + d) }
        for ((k, u) in listOf(.9f, 4.0f, 10.2f, 13.3f, -7.2f, -13.4f).withIndex()) put(fields[(k + 1) % 3], u, -6.7f, 3f, 3f)
        put(schoolYard, SCHOOL_U - .1f, -6.7f, 3f, 3.1f)
        put(fields[1], -2.2f, -9.8f, 3f, 3f); put(fields[0], .9f, -9.8f, 3f, 3f); put(garden, -7.2f, -8.9f, 3f, 2f)
        put(fields[2], 9.4f, 1.6f, 3f, 3f); put(fields[0], 9.4f, 4.7f, 3f, 3f); put(garden, 1.2f, 8.6f, 3f, 2f); put(fields[1], -9.3f, 1.0f, 3f, 3f); put(fields[0], -9.3f, 4.1f, 3f, 3f); put(fields[2], 4.9f, 9.6f, 3f, 3f)
        put(libraryYard, LIBRARY_U - .25f, LIBRARY_V - .25f, 2.6f, 3.4f)
        fun stand(sprite: Sprite, u: Float, v: Float, long: Float = 0f, scale: Float = 1f, sway: Boolean = false) { high += Thing(sprite, u, v, u + v + long, scale, sway); taken += floatArrayOf(u - .5f, v - .5f, u + .5f + long, v + .5f + long) }
        stand(school, SCHOOL_U, SCHOOL_V, SCHOOL_V1 - SCHOOL_V)
        stand(Teachers.figure(Teacher.DEER), SCHOOL_U + .1f, SCHOOL_V1 + .4f); stand(Teachers.figure(Teacher.MACAQUE), SCHOOL_U + .72f, SCHOOL_V1 + .5f)
        stand(library, LIBRARY_U, LIBRARY_V, LIBRARY_W.toFloat())
        stand(Cat.figure, LIBRARY_U + 2.0f, LIBRARY_V + LIBRARY_W.toFloat() + .42f); stand(Art.bush, LIBRARY_U + .12f, LIBRARY_V + 1.62f, scale = .7f)
        stand(Art.sakura, LIBRARY_U + 2.75f, LIBRARY_V + .1f, scale = .8f, sway = true)
        stand(Art.sakura, SCHOOL_U + .35f, -6.2f, scale = .8f, sway = true)
        stand(neighbours, 7.6f, -6.2f, 1.3f); stand(neighbours, -10.3f, -5.6f, 1.3f)
        stand(scarecrow, 2.5f, -5.2f, sway = true)
        stand(Art.shrine, SHRINE_U, SHRINE_V, .5f); stand(Art.bicycle, -5.75f, .2f); taken += floatArrayOf(6.7f, 2.6f, 9.2f, 5.4f); taken += floatArrayOf(-5.8f, -.8f, -4.2f, .9f); taken += floatArrayOf(2.6f, 7.4f, 3.8f, 8.6f)
        stand(gate, -3.9f, -10.6f); stand(busStop, -5.2f, -.8f); stand(stone, 7.4f, -.75f)
        stand(tree, -1.9f, 2.2f, sway = true); stand(tree, -2.2f, 5.6f, scale = .9f, sway = true); stand(Art.sakura, -5.4f, 1.9f, scale = .9f, sway = true); stand(Art.bush, -2.1f, .1f); stand(Art.bush, 7.3f, 1.2f, scale = .9f); stand(Art.bush, 2.7f, 7.4f, scale = .8f); stand(Art.sakura, 8.6f, -1.0f + .1f, scale = .85f, sway = true)

        // the rest by itself: woods all around, meadows in between
        fun free(u: Float, v: Float, m: Float) = v !in ROAD0 - m..ROAD1 + m && u !in STREAM - m..STREAM + STREAM_W + m && !(u in -1.3f - m..6.6f + m && v in -1.3f - m..6.6f + m) && taken.none { u in it[0] - m..it[2] + m && v in it[1] - m..it[3] + m }
        for (cu in -30..34 step 2) for (cv in -30..34 step 2) {
            val u = cu + r.nextFloat() * 1.2f; val v = cv + r.nextFloat() * 1.2f
            val wood = v < -7.5f || u < -11f || u > 14.5f || v > 13.5f
            if (wood) { if (free(u, v, 1.1f)) if (r.nextInt(5) == 0) high += Thing(cedar, u, v, scale = .9f + r.nextFloat() * .4f) else high += Thing(groves[r.nextInt(3)], u, v, scale = .9f + r.nextFloat() * .25f) }
            else if (free(u, v, .5f)) when (r.nextInt(9)) {
                0 -> if (u + v < 4 || u + v > 14.5f) high += Thing(tree, u, v, scale = .85f + r.nextFloat() * .3f, sway = true)
                1 -> high += Thing(Art.bush, u, v, scale = .8f + r.nextFloat() * .3f)
                2, 3, 4 -> low += Thing(blossoms[r.nextInt(3)], u, v)
                else -> low += Thing(tuft, u, v)
            }
        }
        flat = low; tall = high.sortedBy { it.deep }
    }
}
