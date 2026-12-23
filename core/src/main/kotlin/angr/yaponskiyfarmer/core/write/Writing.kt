package angr.yaponskiyfarmer.core.write

/** FINE — every stroke at once; FAIR — with slips mended by oneself; WRONG — a stroke had to be shown. The first two are a right answer. */
enum class Grade { FINE, FAIR, WRONG }

/**
 * A sign being written, stroke after stroke, as calligraphy teaches: the next stroke is either taken — then the model's own one appears
 * in its place — or refused at once, with a [remark]. After TRIES misses in a row the pad shows the stroke ([show]).
 */
data class Writing(val sign: Char, val passed: Int = 0, val misses: Int = 0, val slips: Int = 0, val helped: Boolean = false, val remark: Remark? = null) {
    val shape: Shape get() = Shapes.of(sign)!!
    val over: Boolean get() = passed == shape.strokes.size
    val show: Boolean get() = misses >= TRIES
    val grade: Grade get() = if (helped) Grade.WRONG else if (slips > 0) Grade.FAIR else Grade.FINE

    /** A finished stroke. The same object back — it was only a touch, not a stroke. */
    fun draw(s: Stroke): Writing {
        if (over || s.isEmpty() || length(s) < TOUCH) return this
        val r = Judge.stroke(s, sign, passed)
        // it is shown and still doesn't come out — let it go: the game isn't an examiner
        if (r == null || misses >= TRIES * 2) return copy(passed = passed + 1, misses = 0, remark = null)
        return copy(misses = misses + 1, slips = slips + 1, helped = helped || misses + 1 >= TRIES, remark = r)
    }

    companion object {
        const val TRIES = 3
        private const val TOUCH = .025f
    }
}
