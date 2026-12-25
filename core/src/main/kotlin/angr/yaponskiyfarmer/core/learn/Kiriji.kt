package angr.yaponskiyfarmer.core.learn

/**
 * Kana → kiriji: Japanese in Cyrillic by the Polivanov system (みず → мидзу, がっこう → гакко:).
 * The words are stored in kana only; what the player sees is made here, so a wrong spelling can't slip into a word.
 */
object Kiriji {
    /** How each sign reads: kana/table.txt. ん has no reading of its own: it depends on what comes next. */
    private val single: Map<Char, String> = Kana.sounds - 'ん'
    private val small = Kana.smallSounds
    /** Sounds only borrowed words have: フォ, ティ… */
    private val foreign = Kana.foreign

    /** The word's kana may carry two marks: «|» — a seam between the word's parts (びょう|いん → бё:ин), «*» — は read as «ва». */
    fun plain(marked: String) = marked.filter { it != '|' && it != '*' }

    fun of(kana: String): String = syllables(kana).joinToString("")

    /** The pieces for «собери слово»: がっこう → [гак, ко:], せんせい → [сэн, сэй]. */
    fun syllables(kana: String): List<String> {
        val s = Kana.hira(kana)
        val length = plain(kana).length
        val out = ArrayList<String>()
        fun append(tail: String) { if (out.isEmpty()) out += tail else out[out.size - 1] += tail }
        /** The kana at i with its small ゃゅょ: the Cyrillic and how many characters it took. */
        fun read(i: Int): Pair<String, Int>? {
            val c = s.getOrNull(i) ?: return null
            if (c == '|') return read(i + 1)
            if (c == 'は' && s.getOrNull(i + 1) == '*') return "ва" to 2
            foreign["$c${s.getOrNull(i + 1)}"]?.let { return it to 2 }
            val base = single[c] ?: return null
            val y = small[s.getOrNull(i + 1)] ?: return base to 1
            return base.dropLast(1) + y to 2
        }
        var i = 0
        while (i < s.length) {
            val c = s[i]
            val seam = i > 0 && s[i - 1] == '|'
            // the vowel the word has come to; 0 — none, or a seam: nothing gets longer over it
            val v = if (seam) '0' else out.lastOrNull()?.trimEnd(':')?.lastOrNull() ?: '0'
            val long = out.lastOrNull()?.endsWith(":") == true
            when {
                c == '|' -> i++
                c == 'ー' -> { append(":"); i++ }
                c == 'っ' -> { read(i + 1)?.let { append(it.first.take(1)) }; i++ }
                c == 'ん' -> {
                    val next = read(i + 1)?.first?.first()
                    append(when (next) { null -> "н"; in "пбм" -> "м"; in "аиуэояюё" -> "нъ"; else -> "н" })
                    i++
                }
                c == 'い' && v in "аоуэяюё" -> { append("й"); i++ }
                // いい and いいえ — two sounds; an adjective's end — as after other vowels (おおきい → о:кий); inside a word — a long one (ちいさい → ти:сай)
                c == 'い' && v == 'и' && !long -> { if (out.size == 1 && out[0] == "и") out += "и" else append(if (i == s.length - 1 && length > 2) "й" else ":"); i++ }
                c == 'う' && v in "оёую" && !long -> { append(":"); i++ }
                (c == 'お' && v == 'о' || c == 'あ' && v in "ая" || c == 'え' && v == 'э') && !long -> { append(":"); i++ }
                else -> {
                    val (cyr, n) = read(i) ?: throw IllegalArgumentException("Не кана: «$c» в «$kana»")
                    out += cyr
                    i += n
                }
            }
        }
        return out
    }

    /** How to read it aloud: what the Cyrillic letters hide from a Russian eye. The text is the app's (Texts.kt). */
    enum class Note { LONG, DOUBLE, SI, TI, DZ, HU }

    fun notes(kiriji: String): List<Note> = buildList {
        if (':' in kiriji) add(Note.LONG)
        if (kiriji.zipWithNext().any { (a, b) -> a == b && a !in "аиуэоняюё" }) add(Note.DOUBLE)
        if (Regex("с[ияюё]").containsMatchIn(kiriji)) add(Note.SI)
        if (Regex("т[ияюё]").containsMatchIn(kiriji)) add(Note.TI)
        if ("дз" in kiriji) add(Note.DZ)
        if ("фу" in kiriji) add(Note.HU)
    }
}
