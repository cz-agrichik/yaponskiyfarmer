package angr.yaponskiyfarmer.core.art

import kotlin.math.abs
import kotlin.math.sin

/** The three pictures of the story's beginning; about −170…170 × −150…110 around (0, 0). */
object IntroScene {
    const val PAGES = 3
    const val W = 350f
    const val H = 270f

    private val road = sprite {
        fill(0xA8D977, "M-175-6L10-98L175-14L-8 86Z"); fill(0xF0DCB4, "M-150 14L56-84L88-68L-116 34Z"); stroke(0xFFF6E2, 3, "M-120 16L-90 2M-60-12L-30-26M0-41L30-55")
    }
    private val yard = sprite { fill(0x7DB65B, "M-160 22L0-58L160 22L0 104Z", .45f); fill(0xA8D977, "M-160 12L0-68L160 12L0 92Z") }
    private val petal = sprite { fill(0xFFB3C9, "M0-5Q6-3 3 4Q0 6-3 4Q-6-3 0-5Z") }

    fun build(page: Int, seconds: Float): List<Placed> = when (page) {
        0 -> {
            val shake = abs(sin(seconds * 9f)) * 1.2f
            listOf(Placed(road, 0f, 10f), Placed(Art.sakura, 100f, -44f, .95f), Placed(Art.sakura, -120f, -22f, 1.05f), Placed(Art.bush, 118f, 12f),
                Placed(Art.truck, -44f, -44f - shake, 1.35f), Placed(Art.bush, -30f, 80f, 1.1f))
        }
        1 -> listOf(Placed(yard, 0f, 16f), Placed(Art.sakura, 108f, -6f, 1.05f), Placed(Art.house, -26f, -62f, 1.25f), Placed(Art.paddy, 62f, 52f, 1.05f), Placed(Art.paddy, 106f, 30f, 1.05f),
            Placed(People.figure(Person.GRANNY), -78f, 62f - abs(sin(seconds * 1.7f)) * 2f, 1.5f), Placed(Art.bush, -124f, 34f))
        else -> buildList {
            add(Placed(yard, 0f, 16f)); add(Placed(Art.sakura, -98f, 4f, 1.25f)); add(Placed(Art.sakura, 104f, 2f, 1.1f))
            add(Placed(People.figure(Person.DAD), -34f, 62f - abs(sin(seconds * 1.7f + 1)) * 2f, 1.75f))
            add(Placed(People.figure(Person.GRANNY), 42f, 58f - abs(sin(seconds * 1.7f)) * 2f, 1.65f))
            add(Placed(People.figure(Person.GIRL), 6f, 78f - abs(sin(seconds * 2.6f)) * 5f, 1.75f))
            for (i in 0 until 14) {   // the petals come down
                val t = (seconds * .11f + i * .137f) % 1f
                add(Placed(petal, -150f + (i * 71 % 300) + sin(seconds * 1.3f + i) * 12f, -140f + 230f * t, .9f + i % 3 * .25f, sin(seconds * 2 + i) * .5f))
            }
        }
    }
}
