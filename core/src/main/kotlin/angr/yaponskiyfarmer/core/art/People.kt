package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.art.Clothes.below
import angr.yaponskiyfarmer.core.art.Clothes.top
import angr.yaponskiyfarmer.core.game.Neighbour
import angr.yaponskiyfarmer.core.game.Treat

/** The family and the neighbours; [MORI], the priest of the little shrine, isn't in the game for now. The faces and names are stand-ins until real pictures come (README, «Долг: графика»). */
enum class Person {
    DAD, GIRL, GRANNY, TANAKA, KENTA, MORI, NATSU;
    /** What this one may get new; the skin is that of the face. */
    val treat: Treat? get() = when (this) { GIRL -> Treat.UNIFORM; DAD -> Treat.WORKWEAR; GRANNY -> Treat.KIMONO; else -> null }
    internal val skin: Int get() = when (this) { GIRL -> 0xFFE3D0; DAD -> 0xFBD9C0; GRANNY -> 0xFBDCC6; else -> 0xF3C7AE }
    companion object {
        val family = listOf(DAD, GIRL, GRANNY)
        fun of(n: Neighbour) = when (n) { Neighbour.TANAKA -> TANAKA; Neighbour.KENTA -> KENTA; Neighbour.NATSU -> NATSU }
    }
}

object People {
    private val cache = HashMap<String, Sprite>()
    private fun kept(key: String, draw: SpriteBuilder.() -> Unit): Sprite = synchronized(cache) { cache.getOrPut(key) { sprite(draw) } }

    /** Head and shoulders, about −60…60 × −95…100; [happy] — the eyes laugh. [wears] — Style.id; null — what they came in. */
    fun portrait(p: Person, happy: Boolean, wears: String? = null): Sprite = kept("$p $happy $wears") { body(p, wears); head(p, happy) }

    /** From head to foot, to choose the clothes by: about −52…52 × −95…161. */
    fun dressed(p: Person, wears: String): Sprite = kept("$p in $wears") { below(wears, p.skin); body(p, wears); head(p, true) }

    /** The little figure for the field; (0, 0) — between the feet, about 45 high. */
    fun figure(p: Person, wears: String? = null): Sprite = kept("$p small $wears") {
        val s = when (p) { Person.DAD -> 1.05; Person.GIRL -> .84; Person.GRANNY -> .98; Person.TANAKA -> .97; Person.KENTA, Person.MORI -> 1.04; Person.NATSU -> 1.0 }
        ellipse(0x7FB556, 0, 0, 11 * s, 4 * s)
        at(0, -34 * s, .34 * s) {
            for (x in listOf(-22, 6)) fill(if (wears == null) 0x4A4A66 else Clothes.legs(wears), "M$x 74h16v20q0 6-6 6h-4q-6 0-6-6Z")
            at(0, 22, .68) { body(p, wears) }
            head(p, false)
        }
    }

    private fun SpriteBuilder.body(p: Person, wears: String?) {
        if (wears != null) { top(wears, p.skin); return }
        val (shirt, extra) = when (p) { Person.DAD -> 0x8FB8A0 to 0xFFF7E8; Person.GIRL -> 0xFFFFFF to 0x5F8FD0; Person.GRANNY -> 0xA78BC4 to 0xF7E8F2; Person.TANAKA -> 0x6E9B7A to 0xFFFFFF; Person.KENTA -> 0x3E5C8F to 0xF2B84B; Person.MORI -> 0xF7F5F0 to 0x6CB7B4; Person.NATSU -> 0xF2A03D to 0xFFFFFF }
        fill(shirt, "M-50 100Q-50 56-18 48H18Q50 56 50 100Z")
        fill(0xF3C7AE, "M-10 36H10V50Q0 60-10 50Z")
        when (p) {
            Person.GIRL -> { fill(extra, "M-24 100V52h9V72H15V52h9V100Z"); ellipse(0xFFCE4F, -19, 72, 3); ellipse(0xFFCE4F, 19, 72, 3) }
            Person.DAD -> fill(extra, "M-18 48L0 74L18 48L26 54L4 100H-4L-26 54Z")
            // a white apron with sleeves over the kimono
            Person.TANAKA -> { fill(extra, "M-50 100Q-49 64-26 53L-15 66H15L26 53Q49 64 50 100Z"); stroke(0xD9DEE6, 2, "M-15 66H15M-27 100V76M27 100V76"); fill(0xD9DEE6, "M-10 80H10V92H-10Z") }
            // a white T-shirt under an orange overall
            Person.NATSU -> { fill(extra, "M-50 100Q-50 56-18 48H18Q50 56 50 100Z"); fill(0xF3C7AE, "M-11 46H11V52Q0 62-11 52Z"); fill(shirt, "M-28 100V54h11V70H17V54h11V100Z"); fill(0xD9852A, "M-10 80H10V92H-10Z"); ellipse(0xFFE9A8, -22, 70, 3); ellipse(0xFFE9A8, 22, 70, 3) }
            // the uniform and the strap of the bag
            Person.KENTA -> { fill(0xFFFFFF, "M-14 48L0 62L14 48L9 45H-9Z"); fill(0x2B4470, "M-18 48L-5 64L-14 70L-27 52Z"); fill(0x2B4470, "M18 48L5 64L14 70L27 52Z"); stroke(0x9A6B45, 7, "M-34 56L30 100"); for (y in listOf(74, 90)) ellipse(extra, 6, y, 3.2) }
            Person.MORI -> { fill(extra, "M-50 100Q-50 86-46 80Q-20 74-4 60L0 66L4 60Q20 74 46 80Q50 86 50 100Z"); fill(0xFFFFFF, "M-20 48L4 74L-3 80L-29 53Z"); fill(0xFFFFFF, "M20 48L-4 74L3 80L29 53Z"); stroke(0xD8D3C6, 1.6, "M20 48L-4 74M-20 48L-2 68"); stroke(0xF6E3A6, 2.4, "M-44 90Q0 80 44 90") }
            Person.GRANNY -> { fill(extra, "M20 48L-14 100H-2L28 52Z M-20 48L8 92L14 84L-12 48Z"); fill(0xFFFFFF, "M-50 100Q-50 92-46 82H46Q50 92 50 100Z") }
        }
    }

    private fun SpriteBuilder.eye(x: Int, c: Int, d: Int, happy: Boolean) {
        if (happy) { stroke(d, 4, "M${x - 10} 12Q$x-4 ${x + 10} 12"); return }
        ellipse(0xFFFFFF, x, 8, 11, 14); ellipse(d, x, 9, 9.4, 13); ellipse(c, x, 13.5, 7.4, 7.6)
        ellipse(0xFFFFFF, x - 3.4, 3, 3.8, 4.4); ellipse(0xFFFFFF, x + 3.6, 15, 2.1, 2.4)
        val out = if (x < 0) -1 else 1                                          // the lashes; the outer corner — a little lower and longer
        stroke(d, 3.4, "M${x - 11 * out} 1Q${x - 6 * out}-8 $x-7Q${x + 9 * out}-7 ${x + 13 * out} 4")
    }

    private fun SpriteBuilder.face(skin: Int, c: Int, d: Int, happy: Boolean, mouth: String, open: Boolean = false) {
        fill(skin, "M-42-6Q-43 26-22 39Q0 52 22 39Q43 26 42-6Q38-46 0-46Q-38-46-42-6Z")
        eye(-20, c, d, happy); eye(20, c, d, happy)
        for (x in listOf(-30, 30)) ellipse(0xFF9FAE, x, 25, 7, 4, alpha = .6f)
        if (happy || open) { fill(0xC4505A, "M-9 26H9Q7 38 0 38Q-7 38-9 26Z"); fill(0xFFFFFF, "M-7 26H7L6 29H-6Z") } else stroke(0xA84A4A, 2.6, mouth)
    }

    private fun SpriteBuilder.head(p: Person, happy: Boolean) = when (p) {
        Person.GIRL -> {
            fill(0x6B3F35, "M-38-22Q-74-30-68 14Q-66 34-54 42Q-56 10-36 2Z"); fill(0x6B3F35, "M38-22Q74-30 68 14Q66 34 54 42Q56 10 36 2Z")
            ellipse(0xFFCE4F, -42, -18, 8); ellipse(0xFFCE4F, 42, -18, 8)
            fill(0x6B3F35, "M-47 4Q-52-58 0-60Q52-58 47 4Z")
            face(0xFFE3D0, 0xE8794A, 0x4A2A28, happy, "", open = true)
            fill(0x7D4B3E, "M-45 2Q-50-56 0-58Q50-56 45 2Q38-14 32-24Q26-10 14-6Q18-16 14-26Q4-8-16-6Q-10-16-12-26Q-26-14-45 2Z")
            stroke(0xA96F5C, 5, "M-26-40Q-6-52 18-44")
        }
        Person.DAD -> {
            fill(0x2F3550, "M-47 6Q-54-60 0-62Q54-60 47 6Z")
            face(0xFBD9C0, 0x4F86A8, 0x2A2F45, happy, "M-7 29Q0 34 7 29")
            fill(0x3C4466, "M-46 0Q-58-62-6-64Q50-70 47 0Q42-12 36-26Q20-14-2-22L2-12Q-16-14-24-26Q-34-12-46 0Z")
            stroke(0x6672A0, 5, "M-20-48Q4-58 26-46")
            ring(0x5A4A46, 2.6, -20, 9, 16.5); ring(0x5A4A46, 2.6, 20, 9, 16.5); stroke(0x5A4A46, 2.6, "M-3.5 7Q0 5 3.5 7")
        }
        Person.GRANNY -> {
            ellipse(0xD9D4E4, 0, -60, 20, 17); ellipse(0xF3F0F8, -4, -64, 10, 6)
            stroke(0xE8536F, 4, "M10-70L30-82"); ellipse(0xFFCE4F, 31, -83, 5)
            fill(0xC9C3D8, "M-47 6Q-52-54 0-54Q52-54 47 6Z")
            face(0xFBDCC6, 0x8A6FB0, 0x4A4060, happy, "M-8 27Q0 36 8 27")
            fill(0xDFDAEA, "M-46 2Q-50-54 0-54Q50-54 46 2Q36-28 2-38Q-36-28-46 2Z")
        }
        // a kerchief tied over the hair
        Person.TANAKA -> {
            fill(0x5A4A48, "M-47 10Q-52-52 0-52Q52-52 47 10Z")
            face(0xFAD7BE, 0x9A6A3C, 0x4A332C, happy, "M-9 27Q0 37 9 27")
            fill(0x6E5A56, "M-44 6Q-46-26-20-34Q0-40 20-34Q46-26 44 6Q36-14 20-22Q0-30-20-22Q-36-14-44 6Z")
            fill(0xFFFFFF, "M-50-12Q-50-64 0-66Q50-64 50-12Q28-36 0-36Q-28-36-50-12Z"); fill(0x7FB2E0, "M-49-20Q-30-42 0-42Q30-42 49-20L49.5-13Q28-36 0-36Q-28-36-49.5-13Z")
            for ((x, y) in listOf(-28 to -46, 0 to -54, 28 to -46, -14 to -49, 14 to -49)) ellipse(0x7FB2E0, x, y, 3); fill(0xFFFFFF, "M44-18L64-28L60-12L48-10Z"); fill(0xE8EEF6, "M46-14L62-2L50 2Z")
            stroke(0xD9A48C, 1.8, "M-36 30q3 3 6 2M36 30q-3 3-6 2")
        }
        // the cap with the sign of the post
        Person.KENTA -> {
            fill(0x2C2A33, "M-46 10Q-50-50 0-52Q50-50 46 10Z")
            face(0xFFDFC8, 0x4C7F6A, 0x2C2A33, happy, "M-9 27Q1 37 10 26")
            fill(0x3A3743, "M-45 4Q-48-30-30-36L-22-22L-12-34L-4-20L8-34L16-22L28-36Q48-30 45 4Q38-12 30-18Q22-10 12-14Q4-8-8-13Q-18-8-28-16Q-38-10-45 4Z")
            fill(0x34507F, "M-50-28Q-56-66 0-70Q56-66 50-28Q0-44-50-28Z"); fill(0x4A6CA3, "M-44-46Q-34-64 0-66Q-24-58-30-42Z"); fill(0x24395F, "M-50-28Q0-46 50-28L46-20Q0-36-46-20Z"); fill(0x1B2A47, "M-38-23Q0-37 38-23Q20-15 0-15Q-20-15-38-23Z")
            stroke(0xFF6B5E, 3.6, "M-8-56H8M-8-49.6H8M0-49.6V-41")
        }
        // short copper hair and a yellow bandana with a knot over the forehead
        Person.NATSU -> {
            fill(0xA8492F, "M-50 24Q-56-54 0-56Q56-54 50 24Q42 34 34 24V-6H-34V24Q-42 34-50 24Z")
            face(0xFBD9BD, 0x3E8FA8, 0x6A2E22, happy, "M-9 26Q0 38 9 26")
            fill(0xC25C3B, "M-46 6Q-50-30-28-40L-14-26L-4-40L8-26L20-40Q50-30 46 6Q38-14 26-18Q20-8 8-14Q-2-8-12-15Q-24-8-28-18Q-38-12-46 6Z")
            fill(0xF5C23E, "M-50-22Q-46-50 0-54Q46-50 50-22Q26-42 0-42Q-26-42-50-22Z"); for ((x, y) in listOf(-32 to -38, -12 to -47, 12 to -47, 32 to -38)) ellipse(0xFFF3C4, x, y, 2.8)
            fill(0xF5C23E, "M0-50Q-20-72-24-58Q-22-48 0-50Q20-72 24-58Q22-48 0-50Z"); ellipse(0xE0A52A, 0, -51, 5, 4.4)
            for ((x, y) in listOf(-26 to 16, -21 to 20, 26 to 16, 21 to 20)) ellipse(0xE0A07E, x, y, 1.4)
        }
        // the tall black hat of a priest
        Person.MORI -> {
            fill(0x8D8790, "M-45 10Q-50-48 0-50Q50-48 45 10Z")
            face(0xF8D8C2, 0x5F8F8C, 0x3C3A44, happy, "M-7 29Q0 35 7 29")
            fill(0xA9A3AC, "M-45 2Q-46-34-20-40H20Q46-34 45 2Q38-22 18-28H-18Q-38-22-45 2Z")
            fill(0x26242C, "M-30-34Q-34-84-6-92Q22-94 30-34Q0-44-30-34Z"); fill(0x44414D, "M-22-40Q-24-76-6-86Q-14-66-12-42Z"); fill(0x35323C, "M-31-34Q0-46 31-34L30-28Q0-39-30-28Z")
            stroke(0x8D8790, 4, "M-30-13Q-20-19-11-14M30-13Q20-19 11-14"); fill(0xE9E5EB, "M-9 40Q0 46 9 40Q7 58 0 66Q-7 58-9 40Z"); stroke(0xC6C0CA, 1.4, "M-3 47Q-3 55-1 60M3 47Q3 55 1 60"); stroke(0xE6E2E8, 2.4, "M-12 24Q-6 21 0 24Q6 21 12 24")
        }
    }
}
