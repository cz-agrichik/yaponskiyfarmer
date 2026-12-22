package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import kotlin.math.max

/**
 * All the pictures, by name. For now they are drawn by code — stand-ins (README, «Долг: графика»). A real picture replaces one here
 * and in SpriteDraw.kt; the game itself only knows the names.
 */
object Art {
    private const val BACK = .95f     // the strip of grass around the field: at the back — for the people and the trees
    const val FRONT = .4f
    const val EDGE = -BACK
    const val DEEP = 12f

    // ---------------------------------------------------------------- the field

    val ground = sprite {
        val n = Balance.FIELD
        val a = EDGE; val b = n + FRONT
        poly(0x7DB65B, Iso.p(a - .12, b + .2, -DEEP - 5), Iso.p(b + .2, b + .2, -DEEP - 5), Iso.p(b + .2, a - .12, -DEEP - 5), Iso.p(a, a), alpha = .45f)
        poly(0xB98A64, Iso.p(a, b), Iso.p(b, b), Iso.p(b, b, -DEEP), Iso.p(a, b, -DEEP))
        poly(0x9C7050, Iso.p(b, b), Iso.p(b, a), Iso.p(b, a, -DEEP), Iso.p(b, b, -DEEP))
        poly(0xA8D977, Iso.p(a, a), Iso.p(b, a), Iso.p(b, b), Iso.p(a, b))
        poly(0x97CC68, Iso.p(0, 0), Iso.p(n, 0), Iso.p(n, n), Iso.p(0, n))
    }

    /** A square not opened yet; three kinds, so that the meadow isn't a wallpaper. */
    val meadow: List<Sprite> = List(3) { kind ->
        sprite {
            tile(.03f, 0xA5D873)
            for ((x, y) in listOf(-14 to -4, 12 to 6, 2 to -10, -4 to 9)) stroke(0x83BE58, 1.6, "M$x ${y}q-2-3-2-6M$x ${y}q2-3 3-5")
            when (kind) {
                0 -> { flower(14, -5, 0xFFFFFF); flower(-8, 6, 0xFFD6E2) }
                1 -> { ellipse(0xC9CFC9, 10, 3, 6, 4); ellipse(0xDDE2DD, 9, 1.5, 4, 2.2) }
                else -> flower(-12, -2, 0xFFE27A)
            }
        }
    }
    private fun SpriteBuilder.flower(x: Int, y: Int, c: Int) {
        for ((a, b) in listOf(-2.4 to -.6, 2.4 to -.6, -1.4 to 2.0, 1.4 to 2.0, 0.0 to -2.4)) ellipse(c, x + a, y + b, 1.7)
        ellipse(0xF5B83D, x, y, 1.3)
    }

    /** An open plot: a flooded paddy with low banks. */
    val paddy = sprite {
        tile(.03f, 0xA37C58); tile(.09f, 0x8A6647)
        at(0, 1.4) { tile(.13f, 0x86CBE0) }
        stroke(0xB9E6F2, 1.4, "M-12-3q5-2 9 0M4 5q5-2 9 0")
    }
    private fun SpriteBuilder.tile(inset: Float, c: Int) {
        val a = .5f - inset
        poly(c, Iso.p(-a, -a), Iso.p(a, -a), Iso.p(a, a), Iso.p(-a, a))
    }

    /** The rice from sprouts to harvest: 0…4 (4 — ripe). */
    val rice: List<Sprite> = List(5) { stage ->
        val h = floatArrayOf(5f, 11f, 18f, 22f, 23f)[stage]
        val back = intArrayOf(0x6CBF62, 0x55AE58, 0x459C50, 0x6BAA4C, 0xD9A62E)[stage]
        val front = intArrayOf(0x8AD676, 0x6FC765, 0x5CB65B, 0x8FC458, 0xF2C94A)[stage]
        sprite {
            val rows = listOf(-.27f, 0f, .27f)
            for (sum in listOf(-2, -1, 0, 1, 2)) for (i in 0..2) {   // from the far stalks to the near ones
                val j = sum + 2 - i
                if (j !in 0..2) continue
                val (x, y) = Iso.p(rows[i], rows[j])
                val w = 3f + h * .22f
                at(x, y + 1.5f) {
                    stroke(back, 1.8, "M0 0Q-1 ${-h * .6f} ${-w} ${-h * .8f}M0 0Q1 ${-h * .6f} $w ${-h * .8f}")
                    stroke(front, 2, "M0 0V${-h}M0 0Q-.5 ${-h * .5f} ${-w * .5f} ${-h * .95f}M0 0Q.5 ${-h * .5f} ${w * .5f} ${-h * .95f}")
                    if (stage == 3) for (s in listOf(-1, 1)) stroke(0xD6DE84, 2.6, "M${s * w * .5f} ${-h * .95f}q${s * 2} -2 ${s * 3} 2")
                    if (stage == 4) for (s in listOf(-1, 1)) {
                        stroke(0xFFE08A, 3.2, "M${s * w * .5f} ${-h * .95f}q${s * 3} -3 ${s * 5} 4")
                        ellipse(0xFFF1B8, s * w * .5f + s * 5, -h * .95f + 4.5f, 1.7, 2.1)
                    }
                }
            }
        }
    }
    fun riceStage(growth: Float) = when { growth >= 1f -> 4; growth > .7f -> 3; growth > .4f -> 2; growth > .15f -> 1; else -> 0 }

    // ---------------------------------------------------------------- around the field

    /** The house, HOUSE × HOUSE squares; (0, 0) is its far corner. */
    val house = sprite {
        val n = Balance.HOUSE.toFloat()
        val a = .16f; val b = n - .16f; val wall = 42f; val e = -.06f; val f = n + .06f; val top = 88f; val m = n / 2
        poly(0x86BD5C, Iso.p(.02, .02), Iso.p(n - .02, .02), Iso.p(n - .02, n - .02), Iso.p(.02, n - .02))
        poly(0xFFF4DF, Iso.p(a, b), Iso.p(b, b), Iso.p(b, b, wall), Iso.p(a, b, wall))
        poly(0xECD9BB, Iso.p(b, b), Iso.p(b, a), Iso.p(b, a, wall), Iso.p(b, b, wall))
        fun front(u0: Float, u1: Float, h0: Float, h1: Float, c: Int) = poly(c, Iso.p(u0, b, h0), Iso.p(u1, b, h0), Iso.p(u1, b, h1), Iso.p(u0, b, h1))
        fun side(v0: Float, v1: Float, h0: Float, h1: Float, c: Int) = poly(c, Iso.p(b, v0, h0), Iso.p(b, v1, h0), Iso.p(b, v1, h1), Iso.p(b, v0, h1))
        front(a, a + .07f, 0f, wall, 0x8A5A3C); front(b - .07f, b, 0f, wall, 0x74492F)
        front(.38f, 1.62f, 4f, 34f, 0x8A5A3C)                                   // the sliding paper doors
        for (i in 0..2) {
            val u = .42f + i * .4f
            front(u, u + .36f, 6f, 32f, 0xFFFDF4)
            val (x0, y0) = Iso.p(u + .18f, b, 6); val (x1, y1) = Iso.p(u + .18f, b, 32)
            stroke(0xC9A37C, 1, "M$x0 ${y0}L$x1 $y1")
            val (x2, y2) = Iso.p(u, b, 19); val (x3, y3) = Iso.p(u + .36f, b, 19)
            stroke(0xC9A37C, 1, "M$x2 ${y2}L$x3 $y3")
        }
        side(.55f, 1.4f, 13f, 33f, 0x8A5A3C); side(.61f, 1.34f, 15.5f, 30.5f, 0xFFE39A)
        val (wx0, wy0) = Iso.p(b, .975, 15.5); val (wx1, wy1) = Iso.p(b, .975, 30.5)
        stroke(0x8A5A3C, 1.4, "M$wx0 ${wy0}L$wx1 $wy1")
        val g = b + .13f                                                        // the veranda
        poly(0xC58F60, Iso.p(.3, b, 5), Iso.p(1.7, b, 5), Iso.p(1.7, g, 5), Iso.p(.3, g, 5))
        poly(0xA87448, Iso.p(.3, g, 5), Iso.p(1.7, g, 5), Iso.p(1.7, g, 1), Iso.p(.3, g, 1))
        poly(0x93643D, Iso.p(1.7, g, 5), Iso.p(1.7, b, 5), Iso.p(1.7, b, 1), Iso.p(1.7, g, 1))
        val far = Iso.p(e, e, wall); val right = Iso.p(f, e, wall); val near = Iso.p(f, f, wall); val left = Iso.p(e, f, wall)
        val r1 = Iso.p(.42, m, top); val r2 = Iso.p(n - .42, m, top)
        poly(0x3F5A78, left, far, r1); poly(0x3F5A78, r1, far, right, r2)
        poly(0x5F82A6, left, near, r2, r1); poly(0x4B6C90, near, right, r2)
        for (i in 1..9) {
            val t = i / 10f
            stroke(0x4E7094, 1.8, "M${mix(left.first, near.first, t)} ${mix(left.second, near.second, t)}L${mix(r1.first, r2.first, t)} ${mix(r1.second, r2.second, t)}")
        }
        stroke(0x34506D, 6, "M${r1.first} ${r1.second}L${r2.first} ${r2.second}")
        stroke(0x34506D, 3.4, "M${left.first} ${left.second}L${near.first} ${near.second}L${right.first} ${right.second}")
    }
    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    val sakura = sprite {
        ellipse(0x86BD5C, 0, 0, 26, 8)
        fill(0x7C5340, "M-6 0Q-2-26-12-46L-4-44L0-54L5-42L14-50Q4-24 7 0Z")
        for ((x, y, r) in listOf(Triple(-24, -56, 22), Triple(22, -54, 22), Triple(0, -46, 18))) ellipse(0xF39CB8, x, y, r, r * .86)
        for ((x, y, r) in listOf(Triple(-14, -74, 24), Triple(16, -74, 22))) ellipse(0xFBB9CD, x, y, r, r * .86)
        for ((x, y, r) in listOf(Triple(-6, -88, 17), Triple(-26, -64, 10), Triple(20, -82, 9))) ellipse(0xFFD6E2, x, y, r, r * .86)
    }

    val bush = sprite {
        ellipse(0x7DB65B, 0, 1, 15, 5)
        ellipse(0x5FAE62, -7, -6, 9, 8); ellipse(0x5FAE62, 7, -5, 9, 7); ellipse(0x7AC673, 0, -10, 10, 8.5)
        for ((x, y) in listOf(-6 to -8, 5 to -12, 9 to -4)) ellipse(0xFFB9CC, x, y, 1.8)
    }

    /** The little truck the family came in, with their things; (0, 0) — its far corner, 1.75 squares long. */
    val truck = sprite {
        fun box(u0: Double, u1: Double, v0: Double, v1: Double, h0: Int, h1: Int, top: Int, left: Int, right: Int) {
            poly(left, Iso.p(u0, v1, h0), Iso.p(u1, v1, h0), Iso.p(u1, v1, h1), Iso.p(u0, v1, h1))
            poly(right, Iso.p(u1, v1, h0), Iso.p(u1, v0, h0), Iso.p(u1, v0, h1), Iso.p(u1, v1, h1))
            poly(top, Iso.p(u0, v0, h1), Iso.p(u1, v0, h1), Iso.p(u1, v1, h1), Iso.p(u0, v1, h1))
        }
        box(.0, 1.75, .0, .7, 7, 12, 0x777777, 0x666666, 0x555555)
        for (u in listOf(.35, 1.4)) { val (x, y) = Iso.p(u, .72, 7); ellipse(0x3A3A44, x, y, 7, 8); ellipse(0xDDDDDD, x, y, 3, 3.5) }
        box(.0, 1.1, .0, .7, 12, 20, 0xD8EEF0, 0xBFE3E4, 0xA4D0D3)
        box(.1, .5, .12, .62, 20, 40, 0xE0B27C, 0xC9965F, 0xB38150)
        box(.55, 1.0, .12, .62, 20, 32, 0xF6A5B8, 0xE98AA2, 0xD6748D)
        box(.15, .45, .17, .57, 40, 49, 0x8FC6E8, 0x73AFD6, 0x5F9AC2)
        box(1.15, 1.75, .0, .7, 12, 42, 0xEEFAFA, 0xBFE3E4, 0xA4D0D3)
        poly(0x4D6F86, Iso.p(1.25, .7, 24), Iso.p(1.65, .7, 24), Iso.p(1.65, .7, 38), Iso.p(1.25, .7, 38))
        poly(0x5D8299, Iso.p(1.75, .62, 25), Iso.p(1.75, .08, 25), Iso.p(1.75, .08, 39), Iso.p(1.75, .62, 39))
        for (v in listOf(.12, .58)) { val (x, y) = Iso.p(1.75, v, 16); ellipse(0xFFF1A8, x, y, 2.6, 3) }
    }

    /** The sky, the hills and the meadow for a screen of w × h; the hills meet the meadow at [horizon]. */
    fun backdrop(w: Float, h: Float, horizon: Float) = sprite {
        val s = max(w, h * .6f) / 680f
        poly(0xCFEAF2, 0f to 0f, w to 0f, w to h, 0f to h)
        ellipse(0xFFF3C4, w * .84f, horizon * .3f, 32 * s)
        for ((x, y) in listOf(.1f to .28f, .56f to .16f)) for ((d, r) in listOf(0 to 20, 24 to 26, 50 to 18)) ellipse(0xFFFFFF, w * x + d * s, horizon * y, r * s, r * .6f * s)
        val t = minOf(110 * s, horizon * .42f)
        fill(0xA9D6C4, "M0 ${horizon}V${horizon - t * .5f}Q${w * .13f} ${horizon - t * 1.5f} ${w * .28f} ${horizon - t * .8f}Q${w * .43f} ${horizon - t * 1.7f} ${w * .6f} ${horizon - t * .9f}Q${w * .78f} ${horizon - t * 1.6f} $w ${horizon - t * .6f}V${horizon}Z")
        fill(0x8CC7AE, "M0 ${horizon}V${horizon - t * .2f}Q${w * .2f} ${horizon - t} ${w * .4f} ${horizon - t * .35f}Q${w * .64f} ${horizon - t * 1.05f} $w ${horizon - t * .25f}V${horizon}Z")
        val deep = h - horizon
        poly(0xBFE39A, 0f to horizon - 1, w to horizon - 1, w to h, 0f to h)
        fill(0xB3DB8C, "M0 ${horizon + deep * .06f}Q${w * .3f} ${horizon + deep * .02f} ${w * .55f} ${horizon + deep * .08f}Q${w * .8f} ${horizon + deep * .13f} $w ${horizon + deep * .07f}V${h}H0Z")
        // a stream
        stroke(0xA5D07C, 62 * s, "M${-40 * s} ${horizon + deep * .74f}Q${w * .3f} ${horizon + deep * .66f} ${w * .52f} ${horizon + deep * .78f}Q${w * .76f} ${horizon + deep * .9f} ${w + 40 * s} ${horizon + deep * .74f}")
        stroke(0x9AD6E6, 46 * s, "M${-40 * s} ${horizon + deep * .74f}Q${w * .3f} ${horizon + deep * .66f} ${w * .52f} ${horizon + deep * .78f}Q${w * .76f} ${horizon + deep * .9f} ${w + 40 * s} ${horizon + deep * .74f}")
        for ((x, y) in listOf(.12f to .705f, .36f to .715f, .6f to .82f, .86f to .815f)) stroke(0xD3F0F6, 3 * s, "M${w * x} ${horizon + deep * y}q${10 * s} ${-4 * s} ${20 * s} 0")
        val rnd = kotlin.random.Random(7)
        for (i in 0 until 46) {
            val x = w * rnd.nextFloat(); val y = horizon + deep * (.03f + .95f * rnd.nextFloat())
            if ((y - horizon) / deep in .64f..0.9f) continue
            if (i % 4 == 3) { val c = listOf(0xFFFFFF, 0xFFD6E2, 0xFFE27A)[i % 3]; for ((a, b) in listOf(-3f to 0f, 3f to 0f, 0f to -3f, 0f to 3f)) ellipse(c, x + a * s, y + b * s, 2.3f * s); ellipse(0xF5B83D, x, y, 1.8f * s) }
            else stroke(0x9CCB72, 2 * s, "M$x ${y}q${-3 * s} ${-5 * s} ${-3 * s} ${-9 * s}M$x ${y}q${3 * s} ${-4 * s} ${4 * s} ${-8 * s}")
        }
    }

    // ---------------------------------------------------------------- signs, 24 × 24 around (0, 0)

    val coinIcon = sprite { ellipse(0xD9962B, 0, 1, 11); ellipse(0xFFC94D, 0, -.5, 11, 10.5); ring(0xE5A434, 1.6, 0, -.5, 7.6); poly(0xE5A434, -2.6f to -3.1f, 2.6f to -3.1f, 2.6f to 2.1f, -2.6f to 2.1f) }
    /** A bowl of rice. */
    val riceIcon = sprite {
        ellipse(0xFFFFFF, 0, -2, 8.6, 7); ellipse(0xF1EBDD, 3, -4, 1.6, 1); ellipse(0xF1EBDD, -3, -5.5, 1.6, 1); ellipse(0xF1EBDD, -1, -2, 1.6, 1)
        fill(0xE8536F, "M-11 0H11Q10 9 4 10H-4Q-10 9-11 0Z"); fill(0xC93C58, "M-4 10H4V11.5H-4Z"); stroke(0xFFC2CE, 1.6, "M-7 3.5Q-5 7-2 7.6")
    }
    /** Kotodama, «the soul of words»: a cherry blossom. */
    val kotoIcon = sprite {
        for (i in 0 until 5) {
            val a = Math.toRadians(-90.0 + 72 * i); val x = Math.cos(a) * 5.6; val y = Math.sin(a) * 5.6
            ellipse(0xF07FA3, x, y + .8, 5.2); ellipse(0xFFB3C9, x, y, 5)
        }
        ellipse(0xFFE27A, 0, 0, 2.8)
    }
    val rainIcon = sprite {
        for ((x, y, r) in listOf(Triple(-5, -3, 5), Triple(1, -6, 6), Triple(6, -2, 4.5))) ellipse(0xFFFFFF, x, y, r)
        fill(0xFFFFFF, "M-6-3H7V2H-6Z"); stroke(0xBFE6FF, 2.2, "M-5 5L-6.5 9M0 5L-1.5 9M5 5L3.5 9")
    }
    val soundIcon = sprite { fill(0x5F82A6, "M-9-3.5H-5L1-9V9L-5 3.5H-9Z"); stroke(0x5F82A6, 2.2, "M5-4Q8 0 5 4M8.5-7Q14 0 8.5 7") }
    val bookIcon = sprite {
        fill(0xC94468, "M-11-7Q-5-10 0-7Q5-10 11-7V9Q5 6 0 9Q-5 6-11 9Z"); fill(0xFFFDF6, "M-9.5-6.5Q-4.5-9 0-6V7Q-4.5 4.5-9.5 7Z"); fill(0xFFF3E0, "M9.5-6.5Q4.5-9 0-6V7Q4.5 4.5 9.5 7Z")
        stroke(0xE2A9B8, 1.3, "M-7-3.5Q-4.5-4.5-2.5-3.5M-7 0Q-4.5-1-2.5 0M7-3.5Q4.5-4.5 2.5-3.5M7 0Q4.5-1 2.5 0")
    }
    /** Points down; the lesson's arrow, 24 × 24, the tip at (0, 11). */
    val arrow = sprite { fill(0xFFFFFF, "M-7-12H7V-1H13L0 13L-13-1H-7Z"); fill(0xF2668B, "M-4.6-9.6H4.6V1.4H8L0 9.6L-8 1.4H-4.6Z") }
}
