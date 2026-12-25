package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Neighbour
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

    /** Our land with nothing sown: dug over, with a few holes for the seeds. */
    val bare = sprite {
        tile(.03f, 0xC79A6B); tile(.07f, 0xAE8055)
        for (r in ROWS) poly(0xC79A6B, Iso.p(-.42, r - .09), Iso.p(.42, r - .09), Iso.p(.42, r + .09), Iso.p(-.42, r + .09))
        for (r in ROWS) for (k in ROWS) { val (x, y) = Iso.p(k, r); ellipse(0x8F6643, x, y, 3, 1.6) }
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
        Crop.SOY to ridges(0xA67A57, 0x855E43, 0xBF9168),
        // clear running water over gravel, with stones around
        Crop.WASABI to sprite {
            tile(.03f, 0x8E9A93); tile(.08f, 0x6F7C78)
            at(0, 1.2) { tile(.12f, 0x9ADBE6) }
            ellipses(0xB9C7BE, listOf(floatArrayOf(-16f, 2f, 3.4f, 1.6f), floatArrayOf(-4f, -6f, 3f, 1.4f), floatArrayOf(9f, 6f, 3.6f, 1.7f), floatArrayOf(17f, -1f, 2.8f, 1.3f), floatArrayOf(-3f, 10f, 3f, 1.4f)))
            stroke(0xDDF6FA, 1.5, "M-24 0q5-3 10 0M-6 3q5-3 10 0M8-7q4-2 8 0M4 12q4-2 8 0")
            for ((x, y) in listOf(-33 to 0, -18 to 8, 0 to 16, 18 to 8, 33 to 0)) { ellipse(0xA7B2AB, x, y, 3.6, 2.4); ellipse(0xC9D1CB, x - .8, y - .9, 1.8, 1) }
        },
        // melons lie on straw
        Crop.WATERMELON to sprite {
            tile(.03f, 0xB58B5C); tile(.07f, 0xD9BE82)
            stroke(0xEAD6A0, 1.6, "M-22 0l8-3M-10-7l8 2M0 7l9-3M10-3l8 3M-8 4l7 3M2-11l6 3M-2 13l7-2")
            stroke(0xC4A566, 1.4, "M-15 4l7 1M4-4l8-2M12 5l6-2M-3-1l6 2")
        },
        Crop.TEA to ridges(0x9C7A58, 0x7E5F45, 0xA88462),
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
        // a round bush with three leaves to a stalk, then fuzzy pods — edamame
        Crop.SOY to List(5) { stage ->
            val h = floatArrayOf(4f, 8f, 13f, 16f, 17f)[stage]
            val dark = if (stage == 4) 0x8DB24A else 0x4F9A4C; val light = if (stage == 4) 0xC3D56A else 0x7FC765
            sprite {
                everywhere(ROWS) {
                    at(0, -2) {
                        val w = 2f + h * .42f
                        stroke(0x6E9A4A, 1.8, "M0 0V${-h * .8f}M0 ${-h * .3f}L${-w * .7f} ${-h * .55f}M0 ${-h * .3f}L${w * .7f} ${-h * .55f}")
                        ellipses(dark, listOf(floatArrayOf(-w * .75f, -h * .5f, w * .5f, w * .36f), floatArrayOf(w * .75f, -h * .5f, w * .5f, w * .36f), floatArrayOf(0f, -h * .8f, w * .62f, w * .44f)))
                        ellipses(light, listOf(floatArrayOf(-w * .6f, -h * .62f, w * .36f, w * .22f), floatArrayOf(w * .5f, -h * .66f, w * .36f, w * .22f), floatArrayOf(-w * .1f, -h * .95f, w * .4f, w * .24f)))
                        if (stage == 3) for ((x, y) in listOf(-.7f to -.42f, .55f to -.5f, 0f to -.75f)) ellipse(0xF3E6FF, w * x, h * y, 1.6, 1.4)
                        if (stage == 4) for ((x, y, a) in listOf(Triple(-.8f, -.3f, -1), Triple(.8f, -.34f, 1), Triple(-.1f, -.2f, 1))) at(w * x, h * y) {
                            stroke(0x6F9A2E, 4.6, "M0-3Q${a * 1.6} 1 ${a * 1.2} 5"); stroke(0xD6E86E, 3, "M0-3Q${a * 1.6} 1 ${a * 1.2} 5"); for ((p, q) in listOf(.4 to -1.4, 1.1 to 1.2, 1.2 to 3.8)) ellipse(0xF2F9B6, a * p, q, .9)
                        }
                    }
                }
            }
        },
        // big round leaves over the water; ripe — white flowers and the green root in sight
        Crop.WASABI to List(5) { stage ->
            val h = floatArrayOf(3f, 7f, 11f, 14f, 15f)[stage]
            sprite {
                everywhere(ROWS) {
                    at(0, 0) {
                        val w = 2.4f + h * .34f
                        if (stage == 4) { stroke(0x5E8F45, 5.4, "M0 1V-5"); stroke(0xA5CF6B, 3.6, "M0 .6V-5"); stroke(0x5E8F45, .9, "M-1.8-1.4h3.6M-1.8-3.6h3.6") }
                        stroke(0x8CC97A, 1.5, "M0-3Q${-w * .5f} ${-h * .5f} ${-w} ${-h * .7f}M0-3Q${w * .5f} ${-h * .5f} $w ${-h * .62f}M0-3V${-h}")
                        for ((x, y, k) in listOf(Triple(-1f, -.72f, 1f), Triple(1f, -.64f, 1f), Triple(0f, -1.05f, 1.1f))) at(w * x, h * y, k) {
                            val a = w * .72f; val b = w * .5f
                            fill(0x3F9A55, "M0 ${b}Q${-a * 1.5f} ${b * .5f} ${-a} ${-b * .6f}Q${-a * .4f} ${-b * 1.3f} 0 ${-b * .5f}Q${a * .4f} ${-b * 1.3f} $a ${-b * .6f}Q${a * 1.5f} ${b * .5f} 0 ${b}Z")
                            stroke(0x86CF7E, .9, "M0 ${-b * .4f}V${b * .6f}M0 0L${-a * .6f} ${-b * .3f}M0 0L${a * .6f} ${-b * .3f}")
                        }
                        if (stage >= 3) for ((x, y) in listOf(-1.6f to -1.35f, 1.4f to -1.42f, 0f to -1.6f)) { ellipse(0xFFFFFF, x * 1.4f, h * y, 1.5, 1.3); if (stage == 4) ellipse(0xFFE27A, x * 1.4f, h * y, .6) }
                    }
                }
            }
        },
        // vines on the straw, four big melons
        Crop.WATERMELON to List(5) { stage ->
            val leaf = floatArrayOf(2.4f, 3.8f, 5f, 5.4f, 5.4f)[stage]
            val r = floatArrayOf(0f, 0f, 2.6f, 6f, 8.8f)[stage]
            sprite {
                for ((u, v) in listOf(-.21f to -.21f, .21f to -.21f, -.21f to .21f, .21f to .21f)) {
                    val (x, y) = Iso.p(u, v)
                    at(x, y) {
                        if (stage > 0) stroke(0x5FA655, 1.4, "M-9 1Q-3-4 3 0Q7 3 11 1")
                        ellipses(0x4B9A4F, listOf(floatArrayOf(-8f, 0f, leaf, leaf * .6f), floatArrayOf(8f, -1f, leaf, leaf * .6f), floatArrayOf(-1f, 3f, leaf * .9f, leaf * .5f)))
                        ellipses(0x7CC468, listOf(floatArrayOf(-8.6f, -1f, leaf * .55f, leaf * .3f), floatArrayOf(7.4f, -2f, leaf * .55f, leaf * .3f)))
                        if (stage == 2) for ((a, b) in listOf(-4 to -3, 5 to 2)) ellipse(0xFFD94F, a, b, 1.7, 1.4)
                        if (r > 3f) at(0, -r * .62f) {
                            ellipse(0x3F9A4B, 0, 0, r, r * .9f)
                            stroke(0x1F6B3A, r * .2f, "M0 ${-r * .86f}V${r * .84f}M${-r * .3f} ${-r * .8f}Q${-r * .95f} 0 ${-r * .3f} ${r * .8f}M${r * .3f} ${-r * .8f}Q${r * .95f} 0 ${r * .3f} ${r * .8f}")
                            ellipse(0x8ED07A, -r * .36f, -r * .42f, r * .2f, r * .13f)
                            stroke(0x7A9A4A, 1.4, "M0 ${-r * .85f}q1-2.4 3-2")
                        }
                    }
                }
            }
        },
        // clipped rows, as on the hills of Shizuoka; ripe — with the light young leaves on top
        Crop.TEA to List(5) { stage ->
            val r = floatArrayOf(3f, 4.4f, 5.8f, 6.8f, 7f)[stage]
            sprite {
                for (v in ROWS) for (k in 0..4) {
                    val (x, y) = Iso.p(-.34f + k * .17f, v, 1.5)
                    ellipse(0x2F7A46, x, y - r * .45f, r, r * .72f)
                    ellipse(if (stage == 4) 0x6FBF52 else 0x459A55, x, y - r * .8f, r * .88f, r * .5f)
                    if (stage == 3) ellipse(0x6DB765, x - 1, y - r, r * .4f, r * .2f)
                    if (stage == 4) stroke(0xC9EE8A, 1.7, "M${x - 3} ${y - r * .9f}l-1.6-3.4M${x - 3} ${y - r * .9f}l1.6-3M${x + 2.6f} ${y - r * 1.05f}l-1.4-3.2M${x + 2.6f} ${y - r * 1.05f}l1.8-2.8")
                }
            }
        },
    )
    /** Nine plants on a square, from the far ones to the near ones. */
    private fun SpriteBuilder.everywhere(rows: List<Float>, plant: SpriteBuilder.() -> Unit) {
        for (sum in 0..4) for (i in 0..2) { val j = sum - i; if (j in 0..2) { val (x, y) = Iso.p(rows[i], rows[j]); at(x, y + 1.5f, 1, plant) } }
    }
    /** The fine sort: the same plant in brighter colours, on a golden bed that shines up; the stars over it are set by FarmScene. */
    val finePlants: Map<Crop, List<Sprite>> = Balance.FINE_CROPS.associateWith { c -> plants.getValue(c).map { it.vivid() } }
    val fineBed: Map<Crop, Sprite> = Balance.FINE_CROPS.associateWith { c ->
        Sprite(sprite { tile(-.02f, 0xF6B92B); tile(.02f, 0xFFF3A6) }.ops + bed.getValue(c).ops.map { o -> Op(o.path, mix(o.color, 0xFFC93C, if (c == Crop.RICE) .16f else .42f), o.stroke) } +
            sprite { for ((r, a) in listOf(30 to .16f, 21 to .2f, 12 to .26f)) ellipse(0xFFF6B0, 0, 0, r, r * .5f, alpha = a) }.ops)
    }
    private fun mix(c: Int, to: Int, part: Float): Int {
        fun one(shift: Int): Int { val x = c shr shift and 255; return (x + ((to shr shift and 255) - x) * part).toInt() shl shift }
        return (c and 0xFF000000.toInt()) or one(16) or one(8) or one(0)
    }
    /** Every colour a step farther from grey and a step lighter. */
    private fun Sprite.vivid() = Sprite(ops.map { o ->
        val rgb = listOf(16, 8, 0).map { o.color shr it and 255 }; val grey = rgb.average()
        val (r, g, b) = rgb.map { ((grey + (it - grey) * 1.28) * 1.1 + 6).toInt().coerceIn(0, 255) }
        Op(o.path, (o.color and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b, o.stroke)
    })
    /** A twinkle. */
    val star = sprite { fill(0xFFD84A, "M0-7Q1-1.4 7 0Q1 1.4 0 7Q-1 1.4-7 0Q-1-1.4 0-7Z"); fill(0xFFFFFF, "M0-4.6Q.7-.9 4.6 0Q.7 .9 0 4.6Q-.7 .9-4.6 0Q-.7-.9 0-4.6Z") }

    fun stage(growth: Float) = when { growth >= 1f -> 4; growth > .7f -> 3; growth > .4f -> 2; growth > .15f -> 1; else -> 0 }

    // ---------------------------------------------------------------- what the neighbours gave

    /** Tanaka-san's scarecrow. */
    val scarecrow = sprite {
        ellipse(0x7FB556, 0, 0, 10, 4)
        stroke(0x9A6B45, 3.4, "M0 0V-40M-19-29H19")
        fill(0x6C8FC4, "M-8-32H8L19-31V-24L9-24L11-9H-11L-9-24L-19-24V-31Z"); stroke(0xEAF1FA, 1.5, "M-7-28L0-20L7-28M-10-14H10"); fill(0xE8536F, "M-10-20H10V-17H-10Z")
        for (x in listOf(-20, 20)) stroke(0xE9C873, 1.8, "M$x-27l-2 4M$x-27v5M$x-27l2 4")
        ellipse(0xFBEFD6, 0, -41, 9, 8.5); fill(0xE3B85C, "M-15-45Q-6-48 0-59Q6-48 15-45Q0-41-15-45Z"); stroke(0xB98A3C, 1.2, "M-8-46.5Q-2-50 0-57M8-46.5Q2-50 0-57")
        stroke(0x5A4038, 1.6, "M-5-41.5q1.6-2 3.2 0M1.8-41.5q1.6-2 3.2 0M-2.4-36.6Q0-35 2.4-36.6"); ellipse(0xFF9FAE, -6, -38.4, 1.8, 1.1); ellipse(0xFF9FAE, 6, -38.4, 1.8, 1.1)
    }
    /** The postman's box: round and red, as they were. */
    val postbox = sprite {
        ellipse(0x7FB556, 0, 0, 11, 4.4)
        fill(0xB93A3A, "M-8.5-1Q0 4 8.5-1V-5H-8.5Z"); fill(0xE0473F, "M-7-4Q0 0 7-4V-30H-7Z"); fill(0xF27A6B, "M-7-4Q-5.4-3-4-2.6V-30H-7Z")
        fill(0xC93C38, "M-9-29Q0-24.6 9-29V-32H-9Z"); fill(0xE0473F, "M-9-31.5Q-8-39 0-39.5Q8-39 9-31.5Q0-27.4-9-31.5Z"); ellipse(0xF9A79B, -3, -36, 2.6, 1.4)
        fill(0x4A2F38, "M-4.4-24.4H4.4V-22H-4.4Z"); stroke(0xFFFFFF, 1.5, "M-3.6-17.6H3.6M-3.6-14.8H3.6M0-14.8V-9.6")
    }
    /** Natsu's banner by the road, a nobori: with «rice» on it, to be seen from the pass. */
    val banner = sprite {
        ellipse(0x7FB556, 0, 0, 9, 3.6); stroke(0x8A6A4A, 2.6, "M-8 0V-62"); stroke(0x8A6A4A, 2, "M-9-59H11"); ellipse(0xF2C24F, -8, -63, 2.4, 2.4)
        fill(0xE8536F, "M-6-58H11V-13Q6-10 2.5-13Q-2-16-6-13Z"); fill(0xF27A90, "M-6-58H-3V-14.4Q-4.6-14-6-13Z"); for (y in listOf(-52, -40, -28, -17)) stroke(0xFFFFFF, 1.3, "M-8 ${y}H-5.4")
        ellipse(0xFFFFFF, 3, -45, 6.6, 6.6); stroke(0xD8433B, 1.5, "M3-49.6V-40.4M-1.2-45H7.2M.2-49L1.8-46.8M5.8-49L4.2-46.8M2.6-44.6L-.6-41.2M3.4-44.6L6.6-41.2")
        for ((y, k) in listOf(-33 to 0, -26 to 1, -19 to 0)) stroke(0xFFFFFF, 1.9, if (k == 0) "M-1.6 ${y}q2.3-2.2 4.6 0q2.3 2.2 4.6 0" else "M-1.6 ${y}q2.3 2.2 4.6 0q2.3-2.2 4.6 0")
    }
    /** The stone lantern from the shrine, the gift of its priest: isn't in the game for now, as he himself. */
    val lantern = sprite {
        ellipse(0x7FB556, 0, 0, 13, 5)
        fill(0x9AA39E, "M-11-1Q0 4 11-1L8-6H-8Z"); fill(0xB4BCB7, "M-4-5H4V-20H-4Z"); fill(0x9AA39E, "M0-5H4V-20H0Z"); fill(0xA7B0AA, "M-9-20H9L6.5-24.5H-6.5Z")
        fill(0xC4CBC6, "M-7-24H7V-35H-7Z"); fill(0xFFE48A, "M-4.4-25.6H4.4V-33.4H-4.4Z"); stroke(0xA7B0AA, 1.4, "M0-25V-34M-4.4-29.5H4.4")
        fill(0x98A19C, "M-14-34Q-6-37-4-43H4Q6-37 14-34Q0-30.6-14-34Z"); fill(0xB9C1BC, "M-14-34Q-6-37-4-43H0V-32.4Q-8-32.4-14-34Z"); ellipse(0xB9C1BC, 0, -45, 3.2, 3.6)
        ellipse(0x86B86A, -5, -21.6, 2.4, 1); ellipse(0x86B86A, 8, -34.6, 2.6, 1)
    }

    /** Kenta's red bicycle with the box for the letters: Akamaru. */
    val bicycle = sprite {
        ellipse(0x8ABD5F, 0, 1, 24, 6)
        for (x in listOf(-15, 15)) { ellipse(0x4A4653, x, -9, 9.4, 9.8); ellipse(0xA9D77C, x, -9, 7.2, 7.6); stroke(0xB9BEC8, .9, "M${x - 7} -9h14M$x-16v14M${x - 5}-14l10 10M${x + 5}-14l-10 10"); ellipse(0x4A4653, x, -9, 1.6) }
        stroke(0xD8433B, 3, "M-15-9L-6-24H9L15-9M-6-24L1-9H-15M1-9L9-24"); stroke(0x4A4653, 2.4, "M-6-24L-7.5-28M9-24L8-32H13"); fill(0x4A3A36, "M-13-30Q-7-32-3-28.6Q-8-26.6-13-27.6Z")
        fill(0xE0473F, "M-26-32H-11V-20H-26Z"); fill(0xB93A3A, "M-26-22.6H-11V-20H-26Z"); stroke(0xFFFFFF, 1.4, "M-21.4-29.4h5.8M-21.4-27h5.8M-18.5-27v4")
    }
    /** The little shrine of Inari: a gate, a house for the god and a fox. */
    val shrine = sprite {
        ellipse(0x8ABD5F, 0, 2, 40, 13); fill(0xC9CFC9, "M-22 0L0-9L22 0L0 9Z"); fill(0xAEB6B0, "M-22 0L0 9V13L-22 4Z"); fill(0x9AA39C, "M22 0L0 9V13L22 4Z")
        fill(0xFBF1DD, "M-12-3L0 3V-20L-12-26Z"); fill(0xE4D2B2, "M12-3L0 3V-20L12-26Z"); fill(0x8A5A3C, "M-9-3.4L-3-.4V-16L-9-19Z"); stroke(0xDE5548, 2, "M-12-3V-26M0 3V-20M12-3V-26")
        fill(0x4E5A66, "M-18-23L0-14L4-32L-10-39Z"); fill(0x3E4852, "M18-23L0-14L4-32L10-39Z"); stroke(0xF2C24F, 2, "M-10-39.4L4-32.4L10-39.4")
        // the gate stands before it
        at(-21, 9) { stroke(0xC23B3B, 4.4, "M-13-5V-41M13 8V-28"); stroke(0xDE5548, 1.8, "M-13.8-5V-41M12.2 8V-28"); fill(0x3E4650, "M-21-51L21-30V-26.6L-21-47.6Z"); fill(0xDE5548, "M-20-47.6L20-27.6V-24L-20-44Z"); fill(0xC23B3B, "M-15-38L15-23V-20L-15-35Z") }
        at(20, 9) { ellipse(0xAEB6B0, 0, 1, 7, 3); fill(0xFFFFFF, "M-5 0Q-6-12-1-14Q5-13 5 0Z"); ellipse(0xFFFFFF, -1, -17, 5, 4.4); fill(0xFFFFFF, "M-6-18L-5.4-25L-1.6-20.4ZM4-18L3.4-25L-.4-20.4Z"); fill(0xE8536F, "M-5-12.6Q0-9.6 4.6-12.6L4-9.6Q0-7.6-4.6-9.6Z"); stroke(0x5A4038, .9, "M-3.6-17q.8-1 1.8 0M.4-17q.8-1 1.8 0"); fill(0xFFFFFF, "M4-1Q13-4 10-14Q5-9 4-1Z") }
    }
    /** What somebody thinks of: the thing itself is put into it by FarmScene. */
    val thought = sprite {
        ellipses(0xD9CCD6, listOf(floatArrayOf(0f, 1.2f, 17f, 15f), floatArrayOf(-3f, 18.6f, 3.6f, 2.8f), floatArrayOf(-6f, 24.4f, 2f, 1.6f))); ellipses(0xFFFFFF, listOf(floatArrayOf(0f, 0f, 16f, 14f), floatArrayOf(-3f, 18f, 3f, 2.3f), floatArrayOf(-6f, 24f, 1.5f, 1.2f)))
    }

    // ---------------------------------------------------------------- troubles

    /** The tanuki with a leaf on its head: that is how they turn into teapots. */
    val tanuki = sprite {
        ellipse(0x000000, 0, 1, 15, 5, alpha = .16f)
        fill(0x8A6242, "M9-5Q24-2 25-14Q25-22 18-21Q12-18 10-10Z"); fill(0x5B3F2E, "M23-20Q26-15 24.6-10L19-13.6Q18.6-19 19-21Z")
        ellipse(0xA5774F, 0, -11, 13, 12); ellipse(0xF4DFBE, 0, -8.6, 8.6, 8.6); for (x in listOf(-7, 7)) ellipse(0x5B3F2E, x, 0, 4.6, 2.8)
        for (x in listOf(-10, 10)) { ellipse(0x7A553A, x, -36, 5, 5.4); ellipse(0x4A342A, x, -35.4, 2.6, 3) }
        ellipse(0xA5774F, 0, -27, 15, 12.6); ellipse(0xF4DFBE, 0, -22.6, 9.6, 6.4)
        fill(0x5B3F2E, "M-13.6-28Q-9-34-3-28Q-4-22-10-21.6Q-14-23-13.6-28Z"); fill(0x5B3F2E, "M13.6-28Q9-34 3-28Q4-22 10-21.6Q14-23 13.6-28Z")
        for (x in listOf(-7.6, 7.6)) { ellipse(0xFFFFFF, x, -27, 3.2, 3.6); ellipse(0x2E2228, x, -26.6, 2.3, 2.8); ellipse(0xFFFFFF, x - .8, -27.8, .9) }
        ellipse(0x3A2A2A, 0, -23.6, 2.4, 1.7); stroke(0x3A2A2A, 1.2, "M0-22v1.6q-2 1.8-3.8 .4M0-20.4q2 1.8 3.8 .4"); for (x in listOf(-11, 11)) ellipse(0xFF9FAE, x, -21, 2, 1.2, alpha = .7f)
        fill(0x6DB95B, "M0-38Q8-46 14-42Q10-36 0-38Z"); stroke(0x3F8F49, 1, "M0-38Q6-41 12-41.6")
    }
    val crow = sprite {
        ellipse(0x000000, 0, 1, 9, 3, alpha = .16f); stroke(0x4A4A55, 1.4, "M-2-1V-6M3-1V-6")
        fill(0x2F3142, "M-17-7L-7-13Q-4-21 4-21Q11-20 10-12Q8-4-2-4Q-9-4-17-7Z"); ellipse(0x2F3142, 7, -22, 6.4, 6); fill(0x4A4E68, "M-12-9Q-2-18 5-14Q3-7-5-6.6Z")
        fill(0xF2B84B, "M12.4-23.6L20-21L12.4-19.6Z"); ellipse(0xFFFFFF, 8.6, -23, 2.1); ellipse(0x15151C, 9.1, -22.8, 1.2)
    }
    val crowUp = sprite {
        fill(0x4A4E68, "M-2-14Q-16-34-26-32Q-20-20-8-10Z"); fill(0x2F3142, "M-18-6L-6-12Q0-18 7-16Q12-12 6-8Q-4-3-18-6Z"); fill(0x3B3F56, "M2-14Q4-34 18-38Q18-22 8-12Z")
        ellipse(0x2F3142, 10, -17, 5.6, 5.2); fill(0xF2B84B, "M14.6-19L21.6-17L14.6-15.4Z"); ellipse(0xFFFFFF, 11.4, -18, 1.8); ellipse(0x15151C, 11.8, -17.8, 1)
    }
    /** What hung on Tanaka-san's line. */
    val washing: List<Sprite> = listOf(
        sprite { fill(0xFFFFFF, "M-8-16L-4-18Q0-14.6 4-18L8-16L17-9L12-3L9-6V14H-9V-6L-12-3L-17-9Z"); stroke(0xD8DEE8, 1.4, "M-4-18Q0-13.6 4-18M-4-2v8M4 0v7") },
        sprite { fill(0x7FB2E0, "M-13-14Q0-18 13-13V13Q0 9-13 14Z"); stroke(0xFFFFFF, 2.2, "M-13-7Q0-11 13-6M-13 8Q0 4 13 7"); ellipse(0xFFFFFF, 0, -1, 4.4); ellipse(0x7FB2E0, 1.4, -1.8, 3.4) },
        sprite { fill(0xF7A8BF, "M-7-17H7L19-14V-2L8-4L10 17H-10L-8-4L-19-2V-14Z"); fill(0xC94468, "M-8.6-2H8.6V4H-8.6Z"); stroke(0xFFF3F6, 2, "M-5-17L1-7M5-17L-2-6"); for ((x, y) in listOf(-13 to -8, 13 to -9, -4 to 10, 4 to 12, 6 to -9)) ellipse(0xFFF3F6, x, y, 1.7) },
        sprite { for ((x, c) in listOf(-6 to 0xFFFFFF, 6 to 0xF4F6FA)) at(x, 0) { fill(c, "M-4-13H4V3Q9 6 8 10Q2 13-4 9Z"); fill(0xE8536F, "M-4-13H4V-9.6H-4Z"); stroke(0xD8DEE8, 1.2, "M4 3Q1 4 1 7") } },
        sprite { fill(0x5FA68A, "M-14-12Q0-16 14-12L13 13Q0 9-13 13Z"); for (y in -8..8 step 8) for (x in -9..9 step 6) stroke(0xE4F3DA, 1.3, "M$x ${y}q3-3.4 6 0") },
    )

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
    /** Two pods of edamame. */
    val soyIcon = sprite {
        for ((x, y, k) in listOf(Triple(-3.4, 1.0, .95), Triple(3.6, -.6, 1.0))) at(x, y, k) {
            stroke(0x5E8F2E, 8.6, "M3-7Q-3 0 1 7"); stroke(0xA9D053, 6.2, "M3-7Q-3 0 1 7"); for ((a, b) in listOf(1.9 to -6.2, -.4 to -.6, .7 to 5.2)) { ellipse(0xD6EE8A, a, b, 2.4); ellipse(0xF1FAC4, a - .7, b - .7, .8) }
            stroke(0x6F9A3E, 2, "M3.4-11L5-13")
        }
    }
    /** The root with its little scars, and a leaf. */
    val wasabiIcon = sprite {
        fill(0x4F9A4E, "M2-5Q0-12 7-12Q13-11 10.5-6Q8-1 2-5Z"); stroke(0x9BD88A, 1.1, "M3.4-5.4Q7-7 9-10")
        stroke(0x7DBE63, 2.4, "M-1-4Q0-8 3-9.5M-3-4Q-5-9-8-9.5")
        fill(0x6E9E4C, "M-6-4.5Q0-7 4.5-3.5Q6 3 2 9Q0 12.5-3 11Q-8 5-6-4.5Z"); fill(0xA8CF6E, "M-4.4-3.4Q0-5 3-2.6Q4 3 .8 8Q-1 10-2.4 9Q-6 4-4.4-3.4Z")
        stroke(0x5E8A40, 1.2, "M-4.6 .2Q-1 1.8 3.6 0M-4.4 4Q-1 5.4 2.6 3.8M-3 7.4Q-1 8.4 1 7.4"); ellipse(0x5E8A40, -2.6, -1.8, .8); ellipse(0x5E8A40, 1.6, 2.2, .8)
    }
    /** A slice. */
    val melonIcon = sprite {
        fill(0x2F8A46, "M-11.5-4H11.5Q11 9 0 9.5Q-11 9-11.5-4Z"); fill(0xEAF6D0, "M-9.6-4H9.6Q9 7 0 7.4Q-9 7-9.6-4Z"); fill(0xF0506A, "M-8.4-4H8.4Q7.8 5.6 0 6Q-7.8 5.6-8.4-4Z")
        for ((x, y) in listOf(-4.6 to -.8, 0.0 to -1.4, 4.6 to -.8, -2.2 to 2.4, 2.2 to 2.4)) ellipse(0x4A2F38, x, y, .8, 1.2)
    }
    /** A cup of green tea. */
    val teaIcon = sprite {
        stroke(0xFFFFFF, 1.8, "M-3-7.5q-2-2 0-4M3-7.5q-2-2 0-4")
        fill(0x4F7FA8, "M-8.5-4H8.5L7 8.5Q6.6 10.5 4 10.5H-4Q-6.6 10.5-7 8.5Z"); fill(0x7FAED0, "M-6.6-1H-4.2L-3.4 8H-5.4Z"); ellipse(0x3E6789, 0, -4, 8.5, 2.6); ellipse(0xA9CF5C, 0, -3.7, 7, 1.8)
    }
    fun icon(c: Crop) = when (c) { Crop.RICE -> riceIcon; Crop.DAIKON -> daikonIcon; Crop.STRAWBERRY -> berryIcon; Crop.SOY -> soyIcon; Crop.WASABI -> wasabiIcon; Crop.WATERMELON -> melonIcon; Crop.TEA -> teaIcon }
    fun gift(n: Neighbour) = when (n) { Neighbour.TANAKA -> scarecrow; Neighbour.KENTA -> postbox; Neighbour.NATSU -> banner }
    /** What the neighbours feel. */
    val heartIcon = heart(0xF2668B, 0xFFB3C9)
    val heartEmpty = heart(0xE3D6DD, 0xEFE6EB)
    private fun heart(c: Int, light: Int) = sprite { fill(c, "M0 9.5Q-12 2-10.5-4Q-9-9.5-4-8.5Q-1-7.8 0-5Q1-7.8 4-8.5Q9-9.5 10.5-4Q12 2 0 9.5Z"); stroke(light, 2.2, "M-7.4-3Q-6.8-6-4-6") }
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
