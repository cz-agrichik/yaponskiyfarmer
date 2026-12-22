package angr.yaponskiyfarmer.core.read

import angr.yaponskiyfarmer.core.learn.Kiriji

/** How Japanese is written on the screen. */
enum class Script { KIRIJI, KANA, KANJI }

/** A word of a text: the pieces with the reading over the kanji (null — kana as it is), the kana and the kiriji. */
class JaWord(val parts: List<Pair<String, String?>>, marked: String) {
    val text: String = parts.joinToString("") { it.first }
    val kana: String = Kiriji.plain(marked)
    val isMark: Boolean = text.all { it in MARKS }
    val kiriji: String = when {
        isMark -> text.map { MARKS.getValue(it) }.joinToString("")
        // the particles are read not as they are written
        text == "は" -> "ва"
        text == "へ" -> "э"
        text == "を" -> "о"
        else -> Kiriji.of(marked)
    }
    fun show(s: Script) = when (s) { Script.KIRIJI -> kiriji; Script.KANA -> kana; Script.KANJI -> text }

    companion object { val MARKS = mapOf('。' to '.', '、' to ',', '「' to '«', '」' to '»', '？' to '?', '！' to '!') }
}

/** Reads the notation of grammar/ and stories/: 食[た]べます — the reading in brackets, words through a space. */
object Ja {
    private fun isKanji(c: Char) = c in '一'..'龯' || c == '々'

    fun word(markup: String): JaWord {
        val parts = ArrayList<Pair<String, String?>>()
        val marked = StringBuilder()
        val plain = StringBuilder()
        var i = 0
        fun flush() { if (plain.isNotEmpty()) { val t = Kiriji.plain(plain.toString()); if (t.isNotEmpty()) parts += t to null; marked.append(plain); plain.clear() } }
        while (i < markup.length) {
            if (markup[i] == '[') {
                val end = markup.indexOf(']', i)
                var from = plain.length
                while (from > 0 && isKanji(plain[from - 1])) from--
                require(end > i && from < plain.length) { "Чтение без иероглифов: $markup" }
                val kanji = plain.substring(from)
                plain.setLength(from)
                flush()
                val ruby = markup.substring(i + 1, end)
                parts += kanji to Kiriji.plain(ruby)
                marked.append(ruby)
                i = end + 1
            } else plain.append(markup[i++])
        }
        require(plain.none { isKanji(it) }) { "Иероглиф без чтения: $markup" }
        flush()
        return JaWord(parts, marked.toString())
    }

    fun phrase(markup: String): List<JaWord> = markup.trim().split(Regex("\\s+")).map { word(it) }

    /** Words side by side: a space between, but not before a dot and not after an opening quote. */
    fun <T> join(words: List<T>, word: (T) -> JaWord, script: Script, put: (T, String) -> Unit, gap: () -> Unit) {
        words.forEachIndexed { i, t ->
            val w = word(t)
            if (i > 0 && w.text !in listOf("。", "、", "」", "？", "！") && word(words[i - 1]).text != "「" && (script != Script.KANJI)) gap()
            put(t, w.show(script))
        }
    }
    fun line(words: List<JaWord>, script: Script): String = buildString { join(words, { it }, script, { _, s -> append(s) }, { append(' ') }) }
}
