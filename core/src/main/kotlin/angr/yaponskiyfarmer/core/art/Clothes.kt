package angr.yaponskiyfarmer.core.art

/** What the family wears once it is bought: Style.id of Treat.UNIFORM, WORKWEAR and KIMONO. Everything is in the coordinates of People.body: the neck at (0, 48), the shoulders ±50. */
internal object Clothes {
    private const val BELL = "M-50 100Q-50 56-18 48H18Q50 56 50 100Z"

    /** From the shoulders down to 100: what a portrait shows. */
    fun SpriteBuilder.top(style: String, skin: Int): Unit = when (style) {
        // navy, a sailor's collar with white stripes and a red scarf
        "sailor" -> {
            fill(0x3A4F86, BELL); neck(skin, 66); fill(0xFFFFFF, "M-8.5 56H8.5L0 69Z")
            for (k in SIDES) at(0, 0) { fill(0x283A68, m("M-17 46.5L0 71L-11 82L-41 64Q-34 51-17 46.5Z", k)); stroke(0xFFFFFF, 1.7, m("M-36.5 62.5L-11.5 77.5L-1.8 69", k)); stroke(0xFFFFFF, 1.7, m("M-49 90L-39 92", k)) }
            fill(0xE8536F, "M-5 74L-17 95L-7 97L0 82L7 97L17 95L5 74Z"); fill(0xC93F5B, "M-5.5 69H5.5L6.5 78H-6.5Z")
        }
        // a camel blazer, a white shirt, a bow of the same cloth as the skirt
        "blazer" -> {
            fill(0xC99A66, BELL); fill(0xFFFFFF, "M-18 47L0 88L18 47L9 44H-9Z"); neck(skin, 52); fill(0xF1F3F7, "M-14 45L0 57L-9 64L-19 50Z M14 45L0 57L9 64L19 50Z")
            for (k in SIDES) fill(0xAE7F4C, m("M-20 47L-1 87L-10 90L-34 58Z", k))
            stroke(0x9A6D3E, 1.6, "M0 88V100"); for (y in listOf(93)) ellipse(0xF5D67B, 5, y, 2.4)
            fill(0x9C3B4A, "M0 64L-14 56V72Z M0 64L14 56V72Z"); stroke(0xF3D9A0, 1.2, "M-10 58V70M10 58V70"); ellipse(0x7E2B3A, 0, 64, 3.6, 4)
            fill(0x3F5B8F, "M22 72H33V80Q33 86 27.5 88Q22 86 22 80Z"); ellipse(0xF5D67B, 27.5, 78, 2.6)
        }
        // a dark pinafore with a belt over a white blouse with a round collar
        "jumper" -> {
            fill(0xFFFFFF, BELL); stroke(0xDDE2EA, 1.6, "M-38 100Q-39 80-33 68M38 100Q39 80 33 68")
            fill(0x55617B, "M-31 100Q-28 84-28 70Q-28 54-20 49L-13 50Q-12 68 0 68Q12 68 13 50L20 49Q28 54 28 70Q28 84 31 100Z"); stroke(0x434E66, 1.6, "M-14 70L-16 100M14 70L16 100M0 72V100")
            fill(0x3B4459, "M-29 84H29L30 91H-30Z"); fill(0xE9D9A8, "M-5 83H5V92H-5Z"); fill(0x3B4459, "M-2.5 85.5H2.5V89.5H-2.5Z")
            neck(skin, 52); for (k in SIDES) fill(0xFFFFFF, m("M-9 45L0 55Q-3 64-13 63Q-23 60-19 48Z", k)); stroke(0xDDE2EA, 1.2, "M0 55Q-3 64-13 63Q-23 60-19 48M0 55Q3 64 13 63Q23 60 19 48")
            fill(0xA33B52, "M0 60L-9 55V65Z M0 60L9 55V65Z"); stroke(0xA33B52, 2.2, "M-1 61L-5 74M1 61L5 74"); ellipse(0x7E2B3A, 0, 60, 2.4)
        }
        // a work jacket: a zip, two pockets with flaps, a pen
        "jacket" -> {
            fill(0x7894AD, BELL); neck(skin, 52); fill(0xFFFFFF, "M-9 50Q0 62 9 50L3 66H-3Z"); fill(0x93ABC0, "M-15 45L0 63L-13 73L-31 53Q-24 48-15 45Z M15 45L0 63L13 73L31 53Q24 48 15 45Z")
            stroke(0x5C768E, 1.4, "M-40 100Q-41 82-36 70M40 100Q41 82 36 70"); stroke(0xDCE5EC, 2.2, "M0 64V100"); fill(0xF5C23E, "M-1.8 66H1.8V71H-1.8Z")
            for (k in SIDES) { fill(0x6D889F, m("M-31 77H-12V92H-31Z", k)); fill(0x5C768E, m("M-32 76H-11V81L-21.5 84.5L-32 81Z", k)) }; stroke(0xF7F7F2, 2.2, "M17 70V78"); stroke(0xE8536F, 2.2, "M17 70V72.5")
        }
        // indigo; tied with strings, the left side over the right — see kimono()
        "samue" -> {
            fill(0x3C5284, BELL); stroke(0x4B639A, 1.2, "M-40 74V99M-32 64V99M-24 60V99M32 64V99M40 74V99M24 82V99"); fill(skin, "M10 36H-10V47L1 66L10 50Z")
            fill(0x2C3E68, "M-22 50L3 82L11 73L-10 45Z"); stroke(0xFFFFFF, 2, "M-9 46L6 67"); fill(0x2C3E68, "M22 50L-15 100H-2L31 56Z"); stroke(0xFFFFFF, 2, "M11 46.5L-4 68")
            stroke(0xE7ECF6, 2.4, "M-20 86L-31 80M-20 86L-31 92M-20 86L-25 97M-20 86L-15 96"); ellipse(0xFFFFFF, -20, 86, 2.8)
        }
        // olive overalls in one piece and a towel round the neck
        "overall" -> {
            fill(0x8A9C5E, BELL); stroke(0x6D7E46, 1.4, "M-40 100Q-41 82-36 70M40 100Q41 82 36 70"); stroke(0xE4E8D2, 2.2, "M0 60V100"); neck(skin, 52)
            for (k in SIDES) { fill(0x7B8C50, m("M-34 74L-16 78V88H-34Z", k)); stroke(0xE4E8D2, 1.6, m("M-34 74L-16 78", k)) }; fill(0x6D7E46, "M-49 93H49L50 99H-50Z"); fill(0xD9DCCB, "M-4.5 92H4.5V100H-4.5Z")
            fill(0xFFFFFF, "M-23 46Q0 71 23 46L31 53Q0 87-31 53Z"); fill(0xFFFFFF, "M-28 55L-13 65L-12 95H-27Z"); stroke(0x6BA3D6, 2, "M-26.5 86H-12.6M-26.5 90H-12.4"); stroke(0xDFE5EA, 1.2, "M-13 66V88M-20 52Q0 74 21 51")
        }
        // small flowers all over
        "komon" -> kimono(skin, 0x5FA19B, 0x4B8883, 0xF2DDA4, 0xC9584F) {
            for ((x, y) in SPOTS) { for ((a, b) in listOf(0 to -2, 2 to -.6, 1.2 to 1.7, -1.2 to 1.7, -2 to -.6)) ellipse(0xFDF6E6, x + a.toFloat(), y + b.toFloat(), 1.35); ellipse(0xF2B84B, x, y, 1.1) }
        }
        // the little crosses the dyed thread leaves in the cloth
        "tsumugi" -> kimono(skin, 0x7A5A62, 0x62454D, 0xDDA63F, 0x3F6B5C) { for ((x, y) in SPOTS) stroke(0xF0DEC4, 1.5, "M${x - 2.8} ${y}H${x + 2.8}M$x ${y - 2.8}V${y + 2.8}") }
        // white and blue, with morning glories
        "yukata" -> kimono(skin, 0xF6F9FE, 0xD3DDEE, 0xE26A56, 0xF7D777) {
            for ((x, y, r) in listOf(Triple(-39, 87, 6.4), Triple(-29, 66, 5.2), Triple(37, 78, 6.6), Triple(24, 62, 4.4), Triple(-14, 78, 3.8), Triple(43, 95, 4.2))) { ellipse(0x4F78C2, x, y, r); ellipse(0x7FA3DE, x, y, r * .62); ellipse(0xFFFFFF, x, y, r * .3) }
            for ((x, y) in listOf(-45 to 77, -20 to 60, 28 to 88, 33 to 66, -31 to 96)) ellipse(0x86B27C, x, y, 3.2, 2)
        }
        else -> error("Нет такой одежды: $style")
    }

    /** From the waist to the feet, for the picture to choose by; the soles are at 161. */
    fun SpriteBuilder.below(style: String, skin: Int): Unit = when (style) {
        "sailor" -> { legs(skin, 0x2F3B5C, 0x5A3A2E); skirt(0x3A4F86, 0x283A68) }
        "blazer" -> { legs(skin, 0xFFFFFF, 0x6B4030); skirt(0x9C3B4A, 0x7E2B3A); stroke(0xF3D9A0, 1.3, "M-38 108H38M-43 121H43"); stroke(0x35466E, 2, "M-36.5 103H36.5M-41 115H41") }
        "jumper" -> { legs(skin, 0xFFFFFF, 0x3E3A46); skirt(0x55617B, 0x434E66) }
        "jacket" -> trousers(0x6A8299, 0x536A80, 0x3F4552, 0xF3F1EA)
        "samue" -> { trousers(0x3C5284, 0x2C3E68, 0xFFFFFF, 0xC79A5F) }
        "overall" -> { trousers(0x8A9C5E, 0x6D7E46, 0x48684F, 0x2F4736) }
        "komon" -> hem(0x5FA19B, 0x4B8883, 0xFFFFFF, 0xC9584F) { for ((x, y) in HEM) { for ((a, b) in listOf(0 to -2, 2 to -.6, 1.2 to 1.7, -1.2 to 1.7, -2 to -.6)) ellipse(0xFDF6E6, x + a.toFloat(), y + b.toFloat(), 1.35); ellipse(0xF2B84B, x, y, 1.1) } }
        "tsumugi" -> hem(0x7A5A62, 0x62454D, 0xFFFFFF, 0x3F6B5C) { for ((x, y) in HEM) stroke(0xF0DEC4, 1.5, "M${x - 2.8} ${y}H${x + 2.8}M$x ${y - 2.8}V${y + 2.8}") }
        "yukata" -> hem(0xF6F9FE, 0xD3DDEE, skin, 0x9A6B45) { for ((x, y, r) in listOf(Triple(-19, 112, 5.6), Triple(17, 122, 6.6), Triple(-14, 141, 5.0), Triple(18, 145, 4.4))) { ellipse(0x4F78C2, x, y, r); ellipse(0x7FA3DE, x, y, r * .62); ellipse(0xFFFFFF, x, y, r * .3) }; for ((x, y) in listOf(-9 to 126, 22 to 108, 8 to 137)) ellipse(0x86B27C, x, y, 3.2, 2) }
        else -> error("Нет такой одежды: $style")
    }

    /** What a small figure on the field has under the clothes: the legs. */
    fun legs(style: String): Int = when (style) { "sailor" -> 0x2F3B5C; "blazer", "jumper" -> 0xFFE3D0; "jacket" -> 0x536A80; "samue" -> 0x2C3E68; "overall" -> 0x48684F; "yukata" -> 0xFBDCC6; else -> 0xFFFFFF }

    private val SIDES = listOf(1, -1)
    /** The same path, or its reflection: k = −1. Only for paths of absolute numbers. */
    private fun m(d: String, k: Int): String {
        if (k == 1) return d
        val out = StringBuilder(); var x = true
        for (t in Regex("[A-Za-z]|-?[0-9.]+").findAll(d).map { it.value }) {
            if (t[0].isLetter()) { x = t != "V"; out.append(t) } else { out.append(' ').append(if (x) -t.toFloat() else t.toFloat()); if (out.lastIndexOf("H") <= out.indexOfLast { it in "MLQCZ" }) x = !x }
        }
        return out.toString()
    }
    private fun SpriteBuilder.neck(skin: Int, to: Int) = fill(skin, "M-10 36H10V${to - 10}L0 ${to}L-10 ${to - 10}Z")

    private val SPOTS = listOf(-42 to 92, -38 to 78, -31 to 90, -28 to 66, -25 to 79, -17 to 59, 42 to 92, 38 to 78, 31 to 90, 29 to 66, 25 to 77, 17 to 60, 17 to 88)
    private val HEM = listOf(-24 to 106, -11 to 110, 14 to 105, 25 to 113, -20 to 122, 3 to 121, 18 to 129, -8 to 134, -19 to 146, 8 to 147, 20 to 150)

    private fun SpriteBuilder.kimono(skin: Int, cloth: Int, dark: Int, obi: Int, cord: Int, pattern: SpriteBuilder.() -> Unit) {
        fill(cloth, BELL); pattern(); stroke(dark, 1.8, "M-29 100Q-35 84-27 69M29 100Q35 84 27 69")
        fill(skin, "M10 36H-10V47L1 63L10 50Z")
        // the wearer's right side first, the left over it, so that we see the letter «y»: the other way round only the dead are dressed
        fill(dark, "M-21 49L0 78L9 69L-11 45Z"); fill(0xFFFFFF, "M-12 45.5L6 66L3 70L-15 47Z"); fill(dark, "M21 49L-4 86H9L30 55Z"); fill(0xFFFFFF, "M12 45.5L-3 67L0 71L15 47Z")
        fill(obi, "M-31 82H31L32 100H-32Z"); stroke(0xFFFFFF, 1, "M-31 85.5H31M-32 97H32"); stroke(cord, 3, "M-31.5 91H31.5"); ellipse(cord, 0, 91, 3.6)
    }
    private fun SpriteBuilder.legs(skin: Int, socks: Int, shoes: Int) { for (x in listOf(-21, 7)) { fill(skin, "M$x 128h14v20h-14Z"); fill(socks, "M$x 140h14v14h-14Z"); fill(shoes, "M${x - 2} 151h18v5q0 5-5 5h-8q-5 0-5-5Z") } }
    private fun SpriteBuilder.skirt(c: Int, dark: Int) { fill(c, "M-35 97H35L47 131Q0 139-47 131Z"); stroke(dark, 1.8, "M-22 98L-30 133M-8 98L-11 135M8 98L11 135M22 98L30 133") }
    private fun SpriteBuilder.trousers(c: Int, dark: Int, shoes: Int, sole: Int) {
        for (x in listOf(-26, 5)) { fill(shoes, "M${x - 1} 144h23v11h-23Z"); fill(sole, "M${x - 2} 154h25v3q0 4-4 4h-17q-4 0-4-4Z") }
        fill(c, "M-37 96H37L30 149H3L0 120L-3 149H-30Z"); stroke(dark, 1.8, "M0 100V120M-28 143H-4M28 143H4")
    }
    private fun SpriteBuilder.hem(c: Int, dark: Int, feet: Int, zori: Int, pattern: SpriteBuilder.() -> Unit) {
        for (x in listOf(-20, 4)) { fill(feet, "M$x 148h16v8h-16Z"); fill(zori, "M${x - 2} 155h20v3q0 3-3 3h-14q-3 0-3-3Z") }
        fill(c, "M-36 97H36L28 154H-28Z"); pattern(); stroke(dark, 1.8, "M-9 98Q-2 128-4 154"); fill(dark, "M-28.6 150H28.6L28 154H-28Z")
    }
}
