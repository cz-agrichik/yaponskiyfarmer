package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import kotlin.math.max

/**
 * All the pictures, by name. For now they are drawn by code — stand-ins (README, «Долг: графика»). A real picture replaces one here
 * and in SpriteDraw.kt; the game itself only knows the names.
 */
object Art {
    /** The trodden yard around the field: at the back — for the people and the trees. */
    const val EDGE = -.95f
    const val FRONT = .4f
    private val ROWS = listOf(-.27f, 0f, .27f)   // the rows on a square

    // ---------------------------------------------------------------- the field

    /** The yard and the place of the field on the ground: flat, level with everything around. */
    val yard = sprite {
        val n = Balance.FIELD
        val a = EDGE; val b = n + FRONT
        poly(0xB9DD8C, Iso.p(a, a + .25), Iso.p(a + .25, a), Iso.p(b - .25, a), Iso.p(b, a + .25), Iso.p(b, b - .25), Iso.p(b - .25, b), Iso.p(a + .25, b), Iso.p(a, b - .25))
        poly(0xE0C79A, Iso.p(3.35, -1.2), Iso.p(5.75, -1.2), Iso.p(5.6, -.08), Iso.p(3.5, -.08))        // the truck stands here
        poly(0xE0C79A, Iso.p(-.62, .5), Iso.p(-.2, .5), Iso.p(-.2, 5.2), Iso.p(-.55, 5.0))              // the path along the field
        poly(0x9CCB6E, Iso.p(0, 0), Iso.p(n, 0), Iso.p(n, n), Iso.p(0, n))
    }

    /** Land not bought yet, run wild; three kinds, so that it isn't a wallpaper. */
    val meadow: List<Sprite> = List(3) { kind ->
        sprite {
            tile(.02f, 0x8FC562)
            stroke(0x6FAE4C, 2, listOf(-18 to -1, -9 to -9, 2 to -13, 12 to -7, 20 to 1, -10 to 4, 3 to 0, 11 to 8, 0 to 13).joinToString("") { (x, y) -> "M$x ${y}q-2-5-4-9M$x ${y}q0-6 1-11M$x ${y}q3-4 5-8" })
            when (kind) {
                0 -> { flower(14, -6, 0xFFFFFF); flower(-8, 7, 0xFFD6E2) }
                1 -> { ellipse(0xB9C0BA, 9, 3, 8, 5.4); ellipse(0xD6DCD7, 7.5, 1, 5.4, 3) }
                else -> { flower(-13, -1, 0xFFE27A); flower(6, -8, 0xFFE27A) }
            }
        }
    }
    private fun SpriteBuilder.flower(x: Int, y: Int, c: Int) {
        ellipses(c, listOf(-2.4 to -.6, 2.4 to -.6, -1.4 to 2.0, 1.4 to 2.0, 0.0 to -2.4).map { (a, b) -> floatArrayOf(x + a.toFloat(), y + b.toFloat(), 1.7f, 1.7f) })
        ellipse(0xF5B83D, x, y, 1.3)
    }

    /** Land bought, nothing built: mown, with a peg in each corner. */
    val bare = sprite {
        tile(.02f, 0x9CCB6E); tile(.05f, 0xC9E79B)
        stroke(0xB2D983, 2, "M-14 0h5M4-6h5M6 7h5M-6 9h4")
        for ((a, b) in listOf(-.36f to -.36f, .36f to -.36f, -.36f to .36f, .36f to .36f)) { val (x, y) = Iso.p(a, b); stroke(0xA9744A, 2.6, "M$x ${y}V${y - 6}"); stroke(0xD79A67, 1.2, "M$x ${y - 1}V${y - 6}") }
    }

    /** What the crops grow in. */
    val bed: Map<Crop, Sprite> = mapOf(
        // a flooded paddy with low banks
        Crop.RICE to sprite {
            tile(.03f, 0xA37C58); tile(.09f, 0x8A6647)
            at(0, 1.4) { tile(.13f, 0x86CBE0) }
            stroke(0xB9E6F2, 1.4, "M-12-3q5-2 9 0M4 5q5-2 9 0")
        },
        Crop.DAIKON to ridges(0xB98A5E, 0x9A6F49, 0xCFA376),
        Crop.STRAWBERRY to ridges(0xA97C58, 0x8A6245, 0xE9D9A0),
    )
    val paddy get() = bed.getValue(Crop.RICE)
    private fun ridges(soil: Int, furrow: Int, top: Int) = sprite {
        tile(.03f, soil); tile(.07f, furrow)
        for (r in ROWS) {
            poly(soil, Iso.p(-.42, r - .13), Iso.p(.42, r - .13), Iso.p(.42, r + .13), Iso.p(-.42, r + .13))
            poly(top, Iso.p(-.4, r - .1, 2.5), Iso.p(.4, r - .1, 2.5), Iso.p(.4, r + .08, 2.5), Iso.p(-.4, r + .08, 2.5))
        }
    }
    private fun SpriteBuilder.tile(inset: Float, c: Int) {
        val a = .5f - inset
        poly(c, Iso.p(-a, -a), Iso.p(a, -a), Iso.p(a, a), Iso.p(-a, a))
    }

    /** What grows, from sprouts to harvest: 0…4 (4 — ripe). */
    val plants: Map<Crop, List<Sprite>> = mapOf(
        Crop.RICE to List(5) { stage ->
            val h = floatArrayOf(5f, 11f, 18f, 22f, 23f)[stage]
            val back = intArrayOf(0x6CBF62, 0x55AE58, 0x459C50, 0x6BAA4C, 0xD9A62E)[stage]
            val front = intArrayOf(0x8AD676, 0x6FC765, 0x5CB65B, 0x8FC458, 0xF2C94A)[stage]
            sprite {
                everywhere(ROWS) {
                    val w = 3f + h * .22f
                    stroke(back, 1.8, "M0 0Q-1 ${-h * .6f} ${-w} ${-h * .8f}M0 0Q1 ${-h * .6f} $w ${-h * .8f}")
                    stroke(front, 2, "M0 0V${-h}M0 0Q-.5 ${-h * .5f} ${-w * .5f} ${-h * .95f}M0 0Q.5 ${-h * .5f} ${w * .5f} ${-h * .95f}")
                    if (stage == 3) for (s in listOf(-1, 1)) stroke(0xD6DE84, 2.6, "M${s * w * .5f} ${-h * .95f}q${s * 2} -2 ${s * 3} 2")
                    if (stage == 4) for (s in listOf(-1, 1)) {
                        stroke(0xFFE08A, 3.2, "M${s * w * .5f} ${-h * .95f}q${s * 3} -3 ${s * 5} 4")
                        ellipse(0xFFF1B8, s * w * .5f + s * 5, -h * .95f + 4.5f, 1.7, 2.1)
                    }
                }
            }
        },
        // the leaves grow, then the white shoulders come out of the ground
        Crop.DAIKON to List(5) { stage ->
            val h = floatArrayOf(4f, 8f, 12f, 15f, 16f)[stage]
            sprite {
                everywhere(ROWS) {
                    at(0, -2) {
                        if (stage >= 3) { val r = if (stage == 4) 5f else 3.4f; val up = if (stage == 4) 7f else 3f; fill(0xFFFFFF, "M${-r} 0V${-up}Q${-r} ${-up - 3} 0 ${-up - 3}Q$r ${-up - 3} $r ${-up}V0Q0 3 ${-r} 0Z"); fill(0xCDE8A6, "M${-r} ${-up + 1}V${-up}Q${-r} ${-up - 3} 0 ${-up - 3}Q$r ${-up - 3} $r ${-up}V${-up + 1}Q0 ${-up + 3} ${-r} ${-up + 1}Z") }
                        at(0, floatArrayOf(0f, 0f, 0f, -5f, -9f)[stage]) {
                            val w = 2f + h * .55f
                            stroke(0x4C9C4B, 3, "M0 0Q${-w * .6f} ${-h * .5f} ${-w} ${-h * .55f}M0 0Q${w * .6f} ${-h * .5f} $w ${-h * .55f}")
                            stroke(0x72C262, 3, "M0 0Q${-w * .2f} ${-h * .7f} ${-w * .6f} ${-h}M0 0Q${w * .2f} ${-h * .7f} ${w * .6f} ${-h}M0 0V${-h * .9f}")
                        }
                    }
                }
            }
        },
        // a low bush, white flowers, berries
        Crop.STRAWBERRY to List(5) { stage ->
            val r = floatArrayOf(2.6f, 4.6f, 6.4f, 7.4f, 7.6f)[stage]
            sprite {
                everywhere(ROWS) {
                    at(0, -3) {
                        ellipses(0x3F8F49, listOf(floatArrayOf(-r * .6f, 0f, r * .7f, r * .5f), floatArrayOf(r * .6f, 0f, r * .7f, r * .5f), floatArrayOf(0f, -r * .55f, r * .75f, r * .6f)))
                        ellipses(0x68B95C, listOf(floatArrayOf(-r * .5f, -r * .25f, r * .5f, r * .34f), floatArrayOf(r * .45f, -r * .3f, r * .5f, r * .34f)))
                        if (stage == 3) { ellipse(0xFFFFFF, -r * .4f, -r * .5f, 2.1); ellipse(0xFFFFFF, r * .5f, r * .05f, 2.1); ellipse(0xFFD75E, -r * .4f, -r * .5f, .8); ellipse(0xFFD75E, r * .5f, r * .05f, .8) }
                        if (stage == 4) for ((x, y) in listOf(-.7f to .25f, .55f to .3f, .05f to -.45f)) { fill(0xE8384F, "M${r * x - 2.9f} ${r * y - 1.6f}Q${r * x} ${r * y - 3.8f} ${r * x + 2.9f} ${r * y - 1.6f}Q${r * x + 2.4f} ${r * y + 2.4f} ${r * x} ${r * y + 3.8f}Q${r * x - 2.4f} ${r * y + 2.4f} ${r * x - 2.9f} ${r * y - 1.6f}Z"); ellipse(0xFFC2C9, r * x - .9f, r * y - .6f, .7) }
                    }
                }
            }
        },
    )
    /** Nine plants on a square, from the far ones to the near ones. */
    private fun SpriteBuilder.everywhere(rows: List<Float>, plant: SpriteBuilder.() -> Unit) {
        for (sum in 0..4) for (i in 0..2) { val j = sum - i; if (j in 0..2) { val (x, y) = Iso.p(rows[i], rows[j]); at(x, y + 1.5f, 1, plant) } }
    }
    fun stage(growth: Float) = when { growth >= 1f -> 4; growth > .7f -> 3; growth > .4f -> 2; growth > .15f -> 1; else -> 0 }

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

    /** For the story's beginning: the sky, the hills and the meadow for a screen of w × h; the hills meet the meadow at [horizon]. */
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
    val daikonIcon = sprite {
        fill(0xF1F3EA, "M-5-3Q-6-6 0-6Q6-6 5-3Q5 4 1 10Q0 12-1 10Q-5 4-5-3Z"); fill(0xCDE8A6, "M-5.2-2.6Q-6-6 0-6Q6-6 5.2-2.6Q0-.8-5.2-2.6Z"); stroke(0xD5DACA, 1.2, "M-3.6 1.4h2.6M1.2 4h2")
        stroke(0x4C9C4B, 2.6, "M0-6Q-3-9-7.5-9.5M0-6Q3-9 7.5-9.5"); stroke(0x72C262, 2.6, "M0-6Q-1-9-3-11.5M0-6Q1-9 3-11.5")
    }
    val berryIcon = sprite {
        fill(0xE8384F, "M-8.5-3Q-8-7 0-7Q8-7 8.5-3Q8 5 0 11Q-8 5-8.5-3Z"); fill(0x58AE54, "M0-10Q3-8 8-8.5Q6-5 2.5-5L0-2.5L-2.5-5Q-6-5-8-8.5Q-3-8 0-10Z")
        for ((x, y) in listOf(-4 to 0, 1 to 1, 5 to -1, -1 to 5, 3 to 5)) ellipse(0xFFD98A, x, y, .8, 1.1)
    }
    fun icon(c: Crop) = when (c) { Crop.RICE -> riceIcon; Crop.DAIKON -> daikonIcon; Crop.STRAWBERRY -> berryIcon }
    /** The school: its roof and the clock. */
    val schoolIcon = sprite {
        fill(0xFFF4DF, "M-9-1H9V9H-9Z"); fill(0xC96A5F, "M-11.5 0L-7-6H7L11.5 0Z"); fill(0xFFF4DF, "M-3.4-9H3.4V-3H-3.4Z"); fill(0xA85750, "M-4.8-8.6L0-12.4L4.8-8.6Z")
        ellipse(0xFFFFFF, 0, -5.6, 2.2); stroke(0x4A3B52, .9, "M0-6.9V-5.6L1-5"); fill(0x8A5A3C, "M-2.2 3H2.2V9H-2.2Z"); for (x in listOf(-7, 4)) fill(0x8FC9E0, "M$x 2.6h3v3h-3Z")
    }
    /** The settings. */
    val gearIcon = sprite {
        val rim = (0 until 8).flatMap { i -> listOf(-.27 to 8.6, -.17 to 11.8, .17 to 11.8, .27 to 8.6).map { (a, r) -> val x = i * kotlin.math.PI / 4 + a; (kotlin.math.cos(x) * r).toFloat() to (kotlin.math.sin(x) * r).toFloat() } }
        poly(0x86778E, *rim.toTypedArray()); ellipse(0xFFFBF7, 0, 0, 4)
    }
    /** The board with the orders. */
    val boardIcon = sprite {
        fill(0x9A6B45, "M-10-9H10V9H-10Z"); fill(0xFFF6E2, "M-8-7H-1V1H-8Z"); fill(0xFFE3EA, "M1-6H8V2H1Z"); fill(0xE4F3DA, "M-6 3H4V7.5H-6Z")
        stroke(0xC9A37C, 1.2, "M-6.6-4.6h4M-6.6-2.2h3M2.4-3.6h4M2.4-1.2h3M-4.6 5.2h6"); ellipse(0xE8536F, -4.5, -7, 1.3); ellipse(0xE8536F, 4.5, -6, 1.3)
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
