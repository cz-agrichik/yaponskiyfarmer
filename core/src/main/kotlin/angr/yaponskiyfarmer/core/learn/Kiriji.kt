package angr.yaponskiyfarmer.core.learn

/**
 * Kana → kiriji: Japanese in Cyrillic by the Polivanov system (みず → мидзу, がっこう → гакко:).
 * The words are stored in kana only; what the player sees is made here, so a wrong spelling can't slip into a word.
 */
object Kiriji {
    private val single: Map<Char, String> = buildMap {
        fun row(kana: String, vararg cyr: String) = kana.forEachIndexed { i, c -> put(c, cyr[i]) }
        row("あいうえお", "а", "и", "у", "э", "о")
        row("かきくけこ", "ка", "ки", "ку", "кэ", "ко")
        row("がぎぐげご", "га", "ги", "гу", "гэ", "го")
        row("さしすせそ", "са", "си", "су", "сэ", "со")
        row("ざじずぜぞ", "дза", "дзи", "дзу", "дзэ", "дзо")
        row("たちつてと", "та", "ти", "цу", "тэ", "то")
        row("だぢづでど", "да", "дзи", "дзу", "дэ", "до")
        row("なにぬねの", "на", "ни", "ну", "нэ", "но")
        row("はひふへほ", "ха", "хи", "фу", "хэ", "хо")
        row("ばびぶべぼ", "ба", "би", "бу", "бэ", "бо")
        row("ぱぴぷぺぽ", "па", "пи", "пу", "пэ", "по")
        row("まみむめも", "ма", "ми", "му", "мэ", "мо")
        row("やゆよ", "я", "ю", "ё")
        row("らりるれろ", "ра", "ри", "ру", "рэ", "ро")
        row("わを", "ва", "о")
    }
    private val small = mapOf('ゃ' to "я", 'ゅ' to "ю", 'ょ' to "ё")
    /** Sounds only borrowed words have: フォ, ティ… */
    private val foreign = mapOf("ふぁ" to "фа", "ふぃ" to "фи", "ふぇ" to "фэ", "ふぉ" to "фо", "てぃ" to "ти", "でぃ" to "ди", "うぃ" to "ви", "うぇ" to "вэ", "うぉ" to "во", "しぇ" to "сэ", "ちぇ" to "тэ", "じぇ" to "дзэ")

    /** The word's kana may carry two marks: «|» — a seam between the word's parts (びょう|いん → бё:ин), «*» — は read as «ва». */
    fun plain(marked: String) = marked.filter { it != '|' && it != '*' }

    fun of(kana: String): String = syllables(kana).joinToString("")

    /** The pieces for «собери слово»: がっこう → [гак, ко:], せんせい → [сэн, сэй]. */
    fun syllables(kana: String): List<String> {
        val s = kana.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }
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
        while (i < s.size) {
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
                c == 'い' && v == 'и' && !long -> { if (out.size == 1 && out[0] == "и") out += "и" else append(if (i == s.size - 1 && length > 2) "й" else ":"); i++ }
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
