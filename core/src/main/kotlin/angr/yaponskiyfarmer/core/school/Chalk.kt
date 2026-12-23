package angr.yaponskiyfarmer.core.school

/** How large to write on the blackboard: everything has to fit, on a small phone, too. All in dp. The widths are the font's average ones. */
object Chalk {
    /** A line's height to the letters' size. */
    const val LINE = 1.25f
    private const val LETTER = .6f       // a Cyrillic letter's width; a kana is exactly 1
    private const val LARGEST = 66f
    const val LEAST = 14f

    fun gapWord(size: Float) = size * .22f
    fun gapCell(size: Float) = size * .7f
    fun gapRow(b: Board, size: Float) = size * if (b.rows.size > 2) .1f else .25f
    /** The kiriji under a word. */
    fun under(size: Float) = (size * .38f).coerceIn(11f, 20f)
    /** The kana over a kanji. */
    fun ruby(size: Float) = under(size) * .85f
    fun note(b: Board) = if (b.rows.size > 2) 12f else 14f

    private fun japanese(c: Char) = c in 'ぁ'..'ヿ' || c in '一'..'龯'
    private fun width(t: String, size: Float) = t.sumOf { (if (japanese(it)) 1f else LETTER).toDouble() }.toFloat() * size
    private fun width(c: BoardCell, size: Float, note: Float) = maxOf(c.words.map { maxOf(width(it.text, size), width(it.kiriji ?: "", under(size))) }.sum() + gapWord(size) * (c.words.size - 1), width(c.note ?: "", note))
    fun width(b: Board, size: Float) = b.rows.maxOf { r -> r.map { width(it, size, note(b)) }.sum() + gapCell(size) * (r.size - 1) }
    fun height(b: Board, size: Float) = b.rows.map { r ->
        LINE * (size + (if (r.any { c -> c.words.any { it.kiriji != null } }) under(size) else 0f) + (if (r.any { it.note != null }) note(b) else 0f) + if (r.any { c -> c.words.any { w -> w.ja?.parts?.any { it.second != null } == true } }) ruby(size) else 0f)
    }.sum() + gapRow(b, size) * (b.rows.size - 1)

    /** The largest size that fits. */
    fun size(b: Board, w: Float, h: Float): Float {
        var s = LARGEST
        while (s > 8f && (width(b, s) > w || height(b, s) > h)) s -= 1f
        return s
    }
}
