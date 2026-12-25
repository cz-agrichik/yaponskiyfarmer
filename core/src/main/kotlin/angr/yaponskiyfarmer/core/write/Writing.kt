package angr.yaponskiyfarmer.core.write

import angr.yaponskiyfarmer.core.game.Balance

/**
 * A sign being written, stroke after stroke, as calligraphy teaches: the next stroke is either taken — then the model's own one appears
 * in its place — or refused at once, with a [remark].
 * From memory there are [lives] (Balance.lives): a slip takes one and gives this stroke's line to trace ([show]); when none is left, the try is over.
 * Not every refusal is a slip. A stroke that is right but comes too early is only told about and forgotten, as if it hadn't been drawn. The right stroke
 * from the wrong end or in another place is told about, too, and takes a life only when it is drawn so once more ([warned]).
 * Over the grey model nothing is counted: [lives] is null.
 */
data class Writing(val sign: Char, val lives: Int? = null, val passed: Int = 0, /** slips in the whole sign */ val slips: Int = 0, /** misses at this stroke */ val misses: Int = 0, val remark: Remark? = null, private val gaveUp: Boolean = false, /** told already about the end or the place of this stroke */ val warned: Boolean = false, /** the last refusal cost nothing */ val free: Boolean = false) {
    val shape: Shape get() = Shapes.of(sign)!!
    val done: Boolean get() = passed == shape.strokes.size
    val failed: Boolean get() = gaveUp || lives != null && slips >= lives
    val over: Boolean get() = done || failed
    val left: Int get() = ((lives ?: 0) - slips).coerceAtLeast(0)
    /** The line of the next stroke lies on the paper. A sign of one stroke would be shown whole, so there it doesn't. */
    val show: Boolean get() = lives != null && misses > 0 && shape.strokes.size > 1

    /** A finished stroke. The same object back — it was only a touch, not a stroke. */
    fun draw(s: Stroke): Writing {
        if (over || s.isEmpty() || length(s) < TOUCH) return this
        val r = Judge.stroke(s, sign, passed)
        // it is traced and still doesn't come out — let it go: the game isn't an examiner
        if (r == null || lives == null && misses >= PATIENCE) return copy(passed = passed + 1, misses = 0, remark = null, warned = false, free = false)
        if (r == Remark.ORDER) return copy(remark = r, free = true, misses = if (lives == null) misses + 1 else misses)
        if (lives != null && !warned && (r == Remark.BACKWARDS || r == Remark.ASIDE)) return copy(remark = r, warned = true, free = true)
        return copy(misses = misses + 1, slips = slips + 1, remark = r, free = false)
    }

    /** «Не помню»: a life for the line. There is nothing to give for a sign of one stroke — that is the end of the try. */
    fun hint(): Writing = if (over || lives == null) this else if (shape.strokes.size == 1) copy(gaveUp = true) else if (show) this else copy(misses = misses + 1, slips = slips + 1, remark = null, free = false)

    companion object {
        /** From memory. */
        fun test(sign: Char) = Writing(sign, Balance.lives(Shapes.of(sign)!!.strokes.size))
        const val PATIENCE = 5
        private const val TOUCH = .025f
    }
}
