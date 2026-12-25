package angr.yaponskiyfarmer.core.school

/** A piece of what the teacher says, for one voice. [seen] — how it stands on the screen: what the other voice reads if there is no Japanese one. */
class Spoken(val text: String, val japanese: Boolean, val seen: String = text)

/**
 * The teacher speaks Russian, but the Japanese in his lines has to sound Japanese. The kana and the kanji of a line are heard at once;
 * what is written in Russian letters gets its Japanese in braces, on the screen it isn't seen:
 *   цу{つ}   **цу**{つ}   «ватаси ва»{私は}   ‹ра, ри, ру›{ら、り、る} — the word before the braces, or all that is in the quotes; ‹ › aren't seen either.
 *   人{-} — only seen, nobody says it.
 */
object Speech {
    private const val JA = "[\\u3041-\\u30ff\\u4e00-\\u9fff々、。？]"
    private val marked = Regex("(«[^»]*»|‹[^›]*›|\\*\\*[^*]+\\*\\*|[\\p{L}ー:\\-]+)\\{($JA+|-)\\}")
    private val plain = Regex("[\\u3041-\\u30ff\\u4e00-\\u9fff々]+")

    /** The line as it is read with the eyes. */
    fun seen(text: String): String = text.replace(marked) { it.groupValues[1].removeSurrounding("‹", "›") }

    /** The line as it is heard: by turns Russian and Japanese. */
    fun parts(text: String): List<Spoken> {
        val out = ArrayList<Spoken>()
        fun russian(t: String) {
            var from = 0
            fun add(x: String) = x.replace("**", "").replace(Regex("[«»‹›]"), "").replace(Regex("\\s+"), " ").trim().let { if (it.any(Char::isLetterOrDigit)) out += Spoken(it, false) }
            for (m in plain.findAll(t)) { add(t.substring(from, m.range.first)); out += Spoken(m.value, true); from = m.range.last + 1 }
            add(t.substring(from))
        }
        var from = 0
        for (m in marked.findAll(text)) {
            russian(text.substring(from, m.range.first))
            if (m.groupValues[2] != "-") out += Spoken(m.groupValues[2], true, m.groupValues[1].replace("**", "").trim('«', '»', '‹', '›').replace(":", ""))
            from = m.range.last + 1
        }
        russian(text.substring(from))
        return out
    }
}
