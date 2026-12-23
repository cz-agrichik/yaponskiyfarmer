package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.school.Mood
import angr.yaponskiyfarmer.core.school.Teacher

/** The teachers of the village school. Stand-ins drawn with code, like the family in People. */
object Teachers {
    /** Head and shoulders, −62…62 wide; from [TOP] (the antlers) to [BOTTOM]. */
    fun portrait(t: Teacher, m: Mood): Sprite = portraits.getValue(t to m)
    const val TOP = -128f
    const val BOTTOM = 100f
    private val portraits by lazy { Teacher.entries.flatMap { t -> Mood.entries.map { m -> (t to m) to sprite { body(t); head(t, m) } } }.toMap() }

    /** The little figure by the school; (0, 0) — between the feet. */
    fun figure(t: Teacher): Sprite = figures.getValue(t)
    private val figures by lazy {
        Teacher.entries.associateWith { t ->
            sprite {
                val s = if (t == Teacher.DEER) 1.06 else .86
                ellipse(0xCDB98C, 0, 0, 11 * s, 4 * s)
                at(0, -34 * s, .34 * s) {
                    for (x in listOf(-22, 6)) fill(if (t == Teacher.DEER) 0x5A4438 else 0x8F7B66, "M$x 74h16v20q0 6-6 6h-4q-6 0-6-6Z")
                    at(0, 22, .68) { body(t) }
                    head(t, Mood.CALM)
                }
            }
        }
    }

    private fun SpriteBuilder.body(t: Teacher) = when (t) {
        Teacher.DEER -> {
            fill(0x4F6C94, "M-54 100Q-54 58-18 48H18Q54 58 54 100Z"); fill(0x3F5A80, "M-54 100Q-54 84-48 72L-36 100Z M54 100Q54 84 48 72L36 100Z")
            fill(0xC98D5C, "M-15 26H15V52Q0 66-15 52Z")
            fill(0xFFF7E8, "M-20 47L0 80L20 47L29 53L6 100H-6L-29 53Z"); fill(0xE9D9BC, "M-20 47L0 80L-4 88L-29 53Z")
            for (x in listOf(-34, 34)) { ellipse(0xFFFFFF, x, 78, 4.6, 4.6, alpha = .9f); ellipse(0x4F6C94, x, 78, 1.8) }     // the crests
        }
        Teacher.MACAQUE -> {
            fill(0x3E9C9A, "M-52 100Q-52 58-18 48H18Q52 58 52 100Z")
            for ((x, y) in listOf(-36 to 74, -26 to 92, 36 to 74, 27 to 92, -42 to 94, 42 to 94)) { stroke(0xBFE8E2, 2, "M${x - 5} ${y}Q${x - 2.5} ${y - 4} $x ${y}Q${x + 2.5} ${y + 4} ${x + 5} $y") }
            fill(0xE9DCC8, "M-15 34H15V54Q0 70-15 54Z")
            fill(0xFFFFFF, "M-20 47L10 100H-2L-29 53Z M20 47L-6 92L-13 84L10 47Z")
        }
    }

    private fun SpriteBuilder.eyes(dx: Int, y: Int, c: Int, m: Mood) {
        val d = 0x3A2A2C
        for (s in listOf(-1, 1)) at(s * dx, y) {
            if (m == Mood.HAPPY) stroke(d, 4, "M-9 3Q0-9 9 3") else {
                val k = if (m == Mood.WONDER) 1.12f else 1f
                ellipse(d, 0, 0, 9.4 * k, 12 * k); ellipse(c, 0, 4 * k, 7 * k, 7 * k); ellipse(0xFFFFFF, -3, -4.6 * k, 3.6 * k, 4 * k); ellipse(0xFFFFFF, 3.4, 5.6, 2, 2.2)
                stroke(d, 3, "M${-7 * s} ${-12 * k}Q0 ${-15 * k} ${6 * s} ${-10 * k}Q${10 * s} ${-7 * k} ${12.4 * s} ${-1 * k}")
            }
        }
    }
    private fun SpriteBuilder.mouth(y: Int, m: Mood) = at(0, y) {
        when (m) {
            Mood.CALM -> stroke(0x7A4A44, 2.4, "M-7-1Q-3.5 4 0 0Q3.5 4 7-1")
            Mood.HAPPY -> { fill(0xC4505A, "M-9-2H9Q7 10 0 10Q-7 10-9-2Z"); fill(0xF59AA2, "M-5 6Q0 3 5 6Q3 10 0 10Q-3 10-5 6Z") }
            Mood.WONDER -> { ellipse(0xC4505A, 0, 4, 5, 6.4) }
        }
    }

    private fun SpriteBuilder.head(t: Teacher, m: Mood) = when (t) {
        Teacher.DEER -> {
            // the antlers, with a spring twig caught on one of them
            for (s in listOf(-1, 1)) {
                stroke(0x7E553B, 8, "M${15 * s}-46Q${19 * s}-74 ${36 * s}-90Q${44 * s}-100 ${42 * s}-116M${22 * s}-70Q${36 * s}-70 ${48 * s}-80")
                stroke(0xA5744F, 3, "M${14 * s}-50Q${18 * s}-74 ${34 * s}-90Q${41 * s}-99 ${40 * s}-114")
            }
            for ((x, y) in listOf(38 to -98, 50 to -82)) { ellipses(0xFFC2D3, listOf(0f to -5f, 5f to -1f, 3f to 4.6f, -3f to 4.6f, -5f to -1f).map { (a, b) -> floatArrayOf(x + a, y + b, 4f, 4f) }); ellipse(0xF5B83D, x, y, 2.2) }
            // the ears
            for (s in listOf(-1, 1)) { fill(0xC1834F, "M${30 * s}-32Q${56 * s}-52 ${72 * s}-38Q${66 * s}-14 ${36 * s}-14Z"); fill(0xF6C9BC, "M${38 * s}-28Q${56 * s}-42 ${65 * s}-35Q${60 * s}-20 ${40 * s}-19Z") }
            fill(0xD6995F, "M-42-12Q-42-54 0-54Q42-54 42-12Q42 12 30 26Q20 46 0 46Q-20 46-30 26Q-42 12-42-12Z")
            fill(0xE6B27C, "M-13-53Q-5-26 0 6Q5-26 13-53Q0-56-13-53Z")
            for ((x, y) in listOf(-26 to -38, 27 to -36, -33 to -26, 34 to -24)) ellipse(0xFFF1DC, x, y, 3.6, 3)
            fill(0xFFF1DE, "M-24 26Q-24 8 0 8Q24 8 24 26Q18 45 0 45Q-18 45-24 26Z")
            eyes(22, -7, 0x8A5A2E, m)
            for (x in listOf(-32, 32)) ellipse(0xFF9FAE, x, 12, 6.4, 4, alpha = .6f)
            fill(0x4A3436, "M-9 15Q0 9 9 15Q8 24 0 25Q-8 24-9 15Z"); ellipse(0xFFFFFF, -3, 16, 2.4, 1.6, alpha = .8f)
            mouth(31, m)
        }
        Teacher.MACAQUE -> {
            for (s in listOf(-1, 1)) { ellipse(0xB49A80, 48 * s, 0, 12, 14); ellipse(0xF0A896, 49 * s, 0, 7, 9) }
            fill(0xBFA58A, "M-50 6Q-56-52 0-56Q56-52 50 6Q56 22 44 28Q46 40 30 42Q16 52 0 50Q-16 52-30 42Q-46 40-44 28Q-56 22-50 6Z")
            fill(0xD9C5AB, "M-44 28Q-46 40-30 42Q-16 52 0 50Q16 52 30 42Q46 40 44 28Q30 42 0 42Q-30 42-44 28Z")
            fill(0xF4AD9A, "M0-22Q14-38 32-26Q42-14 36 4Q38 34 0 42Q-38 34-36 4Q-42-14-32-26Q-14-38 0-22Z")
            fill(0xFAC7B6, "M-22 20Q-20 8 0 8Q20 8 22 20Q20 38 0 40Q-20 38-22 20Z")
            eyes(18, -5, 0xC98A2E, m)
            for (x in listOf(-28, 28)) ellipse(0xEE7F78, x, 12, 6.4, 4, alpha = .7f)
            ellipse(0xC76F62, -3.6, 15, 1.9, 1.5); ellipse(0xC76F62, 3.6, 15, 1.9, 1.5)
            mouth(25, m)
            // a folded towel, straight from the hot spring
            fill(0xDCE7EB, "M-33-46Q0-60 33-46Q36-54 33-60Q0-74-33-60Q-36-54-33-46Z"); fill(0xFFFFFF, "M-31-56Q0-70 31-56Q34-62 31-67Q0-81-31-67Q-34-62-31-56Z"); stroke(0x7FB9D6, 2.6, "M-32-61Q0-75 32-61")
        }
    }
}
