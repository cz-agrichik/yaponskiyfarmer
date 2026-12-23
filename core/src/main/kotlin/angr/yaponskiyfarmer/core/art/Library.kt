package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.school.Mood
import kotlin.random.Random

/** The librarian: a very fat ginger cat in glasses. A stand-in drawn with code, like the teachers. */
object Cat {
    /** He sits; about −90…90 wide, from [TOP] (the ears) to [BOTTOM] (the paws). */
    fun portrait(m: Mood): Sprite = portraits.getValue(m)
    const val TOP = -76f
    const val BOTTOM = 122f
    private val portraits by lazy { Mood.entries.associateWith { m -> sprite { cat(m) } } }

    /** By the door of the library; (0, 0) — between the paws. */
    val figure by lazy { sprite { ellipse(0x8FB765, 0, 0, 21, 6.5); at(0, -29, .25) { cat(Mood.CALM) } } }

    private const val FUR = 0xF4AE60
    private const val DARK = 0xD98838
    private const val CREAM = 0xFFF2DE

    private fun SpriteBuilder.cat(m: Mood) {
        // the body is mostly belly
        fill(FUR, "M-44 6Q-92 40-90 88Q-90 120-56 122H56Q90 120 90 88Q92 40 44 6Z")
        fill(0xE59C4C, "M-90 88Q-90 120-56 122H56Q90 120 90 88Q88 106 56 110H-56Q-88 106-90 88Z")
        for (s in listOf(-1, 1)) stroke(DARK, 6.5, "M${s * 80} 52Q${s * 66} 54 ${s * 58} 62M${s * 87} 72Q${s * 72} 73 ${s * 64} 80M${s * 87} 92Q${s * 76} 92 ${s * 68} 97")
        fill(CREAM, "M0 30Q56 34 56 78Q56 116 0 116Q-56 116-56 78Q-56 34 0 30Z")
        // the tail lies round the feet
        stroke(DARK, 19, "M74 108Q60 124 24 118"); stroke(FUR, 15, "M76 106Q60 121 24 117"); stroke(DARK, 6, "M61 110l3 10M47 112l2 10"); ellipse(CREAM, 21, 117, 9, 7.6)
        // the paws are folded on the belly, over a book
        at(-4, 76) { fill(0x3F6E8F, "M-31-17H27Q31-17 31-13V17Q31 21 27 21H-31Z"); fill(0x5E93B5, "M-31-17H-25V21H-31Z"); fill(0xFFF7E6, "M-17-8H19V1H-17Z"); stroke(0xD98838, 2, "M-11-3.5H13") }
        for (s in listOf(-1, 1)) { stroke(FUR, 21, "M${s * 62} 46Q${s * 62} 74 ${s * 37} 80"); ellipse(CREAM, s * 34 - 2, 80, 12.5, 10); stroke(0xE3C9A6, 1.6, "M${s * 34 - 5} 75v7M${s * 34 + 1} 75v7") }
        for (s in listOf(-1, 1)) { ellipse(CREAM, s * 33, 117, 19, 8.4); stroke(0xE3C9A6, 1.6, "M${s * 33 - 5} 113v6M${s * 33 + 5} 113v6") }
        // the collar with a bell
        fill(0xD6455D, "M-47 14Q0 44 47 14L50 23Q0 55-50 23Z"); ellipse(0xF7C548, 0, 41, 8.6); stroke(0xB98420, 2, "M-7 40H7M0 43.5v4"); ellipse(0xFFF0B8, -3, 37, 2.4, 1.6)
        // the ears
        for (s in listOf(-1, 1)) { fill(FUR, "M${s * 62}-22Q${s * 68}-60 ${s * 60}-75Q${s * 40}-68 ${s * 22}-46Z"); fill(0xF9C6B4, "M${s * 57}-34Q${s * 60}-54 ${s * 56}-63Q${s * 44}-57 ${s * 34}-46Z") }
        // the head is wider than it is tall
        fill(FUR, "M-70-6Q-70-52 0-52Q70-52 70-6Q70 36 0 36Q-70 36-70-6Z")
        stroke(DARK, 6.5, "M0-49V-33M-15-47Q-14-38-11-34M15-47Q14-38 11-34")
        for (s in listOf(-1, 1)) stroke(DARK, 5, "M${s * 68}-12Q${s * 58}-11 ${s * 52}-7M${s * 68} 3Q${s * 59} 3 ${s * 53} 6")
        fill(CREAM, "M0 6Q30 0 33 16Q34 34 0 35Q-34 34-33 16Q-30 0 0 6Z")
        for (s in listOf(-1, 1)) ellipse(0xFF9A8A, s * 47, 15, 8.4, 5, alpha = .55f)
        eyes(m)
        for (s in listOf(-1, 1)) stroke(0xFFFFFF, 1.6, "M${s * 38} 15Q${s * 60} 12 ${s * 78} 6M${s * 38} 20Q${s * 60} 21 ${s * 79} 20")
        fill(0xE0707A, "M-5.6 8Q0 5 5.6 8Q3 14 0 14Q-3 14-5.6 8Z")
        when (m) {
            Mood.CALM -> stroke(0x7A4A3A, 2.6, "M-11 18Q-6 25 0 17Q6 25 11 18")
            Mood.HAPPY -> { fill(0xC4505A, "M-8 19Q0 22 8 19Q7 31 0 31Q-7 31-8 19Z"); stroke(0x7A4A3A, 2.6, "M-13 17Q-7 24 0 17Q7 24 13 17") }
            Mood.WONDER -> ellipse(0xC4505A, 0, 23, 4.4, 5.4)
        }
        // the glasses have slid down the nose
        for (s in listOf(-1, 1)) { ellipse(0xFFFFFF, s * 25, -7, 17, 16, alpha = .16f); ring(0x5B4636, 2.8, s * 25, -7, 17) }
        stroke(0x5B4636, 2.8, "M-8-8Q0-13 8-8M-42-9L-56-14M42-9L56-14")
    }
    private fun SpriteBuilder.eyes(m: Mood) {
        val d = 0x3B2A24
        for (s in listOf(-1, 1)) at(s * 25, -7) {
            when (m) {
                Mood.HAPPY -> stroke(d, 3.8, "M-9 3Q0-9 9 3")
                // half asleep, as always
                Mood.CALM -> { fill(d, "M-10.5-1H10.5Q10 10 0 10Q-10 10-10.5-1Z"); fill(0x8FB84A, "M-7.5 0H7.5Q7 8.4 0 8.4Q-7 8.4-7.5 0Z"); fill(d, "M-3 0H3V7Q0 9.4-3 7Z"); ellipse(0xFFFFFF, -4, 2.6, 2.2, 2); stroke(d, 3.4, "M-12.5-1.4Q0-3.4 12.5-1.4") }
                Mood.WONDER -> { ellipse(d, 0, 0, 10.6, 11.6); ellipse(0x8FB84A, 0, .6, 8.4, 9.2); ellipse(d, 0, .6, 5, 7); ellipse(0xFFFFFF, -3.4, -4, 3, 3.2) }
            }
        }
    }
}

/** The library inside, for a place [w] × [h] (in dp): the shelves, the counter and the cat on it. What he says is written by the app from [bubble] to the right. */
class LibraryRoom(val w: Float, val h: Float) {
    private val counter = h - 30f
    /** On a narrow screen the cat is thinner than he would like: his words need the place. */
    val scale = minOf((counter - 6f) / (Cat.BOTTOM - Cat.TOP), w * .36f / 180f)
    val catX = 14f + 90f * scale
    val catY = counter + 6f - Cat.BOTTOM * scale
    /** The left edge of the place for his words, and the height of his mouth. */
    val bubble = catX + 90f * scale + 14f
    val mouth = catY + 14f * scale

    val back: Sprite = sprite {
        fill(0xF4E3C6, "M0 0H${w}V${h}H0Z")
        fill(0x8A5D3C, "M0 0H${w}V${counter}H0Z")
        val r = Random(4)
        val rows = 3; val tall = counter / rows
        val spines = listOf(0xD9656B, 0xE9A64B, 0x6FA96B, 0x5C93BD, 0x9A7FBE, 0xF1D9A8, 0x4E7F86, 0xC97F9B)
        for (row in 0 until rows) {
            val y = (row + 1) * tall
            fill(0x74492D, "M0 ${y - tall + 5}H${w}V${y - 3}H0Z")
            var x = 4f + r.nextInt(8)
            while (x < w - 6) {
                when (r.nextInt(12)) {
                    0 -> x += 12f + r.nextInt(12)   // somebody is reading it
                    1 -> { val c = spines[r.nextInt(spines.size)]; for (i in 0..2) fill(if (i == 1) 0xF1D9A8 else c, "M$x ${y - 9 - i * 6}h${30 - i * 3}v5.4h-${30 - i * 3}Z"); x += 34f }
                    else -> {
                        val a = 7f + r.nextInt(6); val b = tall * (.58f + r.nextFloat() * .24f); val c = spines[r.nextInt(spines.size)]
                        fill(c, "M$x ${y - 3 - b}h${a}v${b}h-${a}Z"); fill(0xFFF6E0, "M$x ${y - 3 - b * .78f}h${a}v${b * .16f}h-${a}Z", alpha = .75f); x += a + 1f
                    }
                }
            }
            fill(0xA87449, "M0 ${y - 3}H${w}V${y + 3}H0Z"); fill(0xC08A5A, "M0 ${y - 3}H${w}V${y - 1}H0Z")
        }
        // the counter
        fill(0xB77B4C, "M0 ${counter}H${w}V${h}H0Z"); fill(0xD39A66, "M0 ${counter - 2}H${w}V${counter + 8}H0Z"); fill(0xE8B682, "M0 ${counter - 2}H${w}V${counter}H0Z")
        for (i in 1..(w / 60).toInt()) stroke(0xA56C40, 1.4, "M${i * 60 - 20} ${counter + 9}V$h")
    }
    /** On the counter, before the cat. */
    val front: Sprite = sprite {
        at(w - 46, counter + 4) { fill(0xD9656B, "M-26 0H20V-8H-26Z"); fill(0xFFF7E8, "M-24-1.6H20V-6.4H-24Z"); fill(0x5C93BD, "M-22-8H22V-15H-22Z"); fill(0xFFF7E8, "M-20-9.6H22V-13.4H-20Z") }
        at(w - 92, counter + 4) { fill(0xFFFFFF, "M-9-14H9Q8 0 3 0H-3Q-8 0-9-14Z"); fill(0x9CC97C, "M-8-14H8Q7-11 0-11Q-7-11-8-14Z"); stroke(0xBCD3DB, 1.4, "M-7-7H7") }
    }
}
