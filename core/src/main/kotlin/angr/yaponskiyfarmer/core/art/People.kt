package angr.yaponskiyfarmer.core.art

/** The family. The faces and names are stand-ins until real pictures come (README, «Долг: графика»). */
enum class Person { DAD, GIRL, GRANNY }

object People {
    /** Head and shoulders, about −60…60 × −95…100; [happy] — the eyes laugh. */
    fun portrait(p: Person, happy: Boolean): Sprite = portraits.getValue(p to happy)
    private val portraits = Person.entries.flatMap { p -> listOf(true, false).map { h -> (p to h) to sprite { body(p); head(p, h) } } }.toMap()

    /** The little figure for the field; (0, 0) — between the feet, about 45 high. */
    fun figure(p: Person): Sprite = figures.getValue(p)
    private val figures = Person.entries.associateWith { p ->
        sprite {
            val s = when (p) { Person.DAD -> 1.05; Person.GIRL -> .84; Person.GRANNY -> .98 }
            ellipse(0x7FB556, 0, 0, 11 * s, 4 * s)
            at(0, -34 * s, .34 * s) {
                for (x in listOf(-22, 6)) fill(0x4A4A66, "M$x 74h16v20q0 6-6 6h-4q-6 0-6-6Z")
                at(0, 22, .68) { body(p) }
                head(p, false)
            }
        }
    }

    private fun SpriteBuilder.body(p: Person) {
        val (shirt, extra) = when (p) { Person.DAD -> 0x8FB8A0 to 0xFFF7E8; Person.GIRL -> 0xFFFFFF to 0x5F8FD0; Person.GRANNY -> 0xA78BC4 to 0xF7E8F2 }
        fill(shirt, "M-50 100Q-50 56-18 48H18Q50 56 50 100Z")
        fill(0xF3C7AE, "M-10 36H10V50Q0 60-10 50Z")
        when (p) {
            Person.GIRL -> { fill(extra, "M-24 100V52h9V72H15V52h9V100Z"); ellipse(0xFFCE4F, -19, 72, 3); ellipse(0xFFCE4F, 19, 72, 3) }
            Person.DAD -> fill(extra, "M-18 48L0 74L18 48L26 54L4 100H-4L-26 54Z")
            Person.GRANNY -> { fill(extra, "M-20 48L14 100H2L-28 52Z M20 48L-8 92L-14 84L12 48Z"); fill(0xFFFFFF, "M-50 100Q-50 92-46 82H46Q50 92 50 100Z") }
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
    }
}
