package angr.yaponskiyfarmer.core.school

/**
 * A lesson being played: which line is said now and what may be answered. Nothing changes inside — every step gives a new Talk,
 * so the screen just shows the current one. [board] — what is on the blackboard, [right] — tests passed at the first try.
 */
class Talk private constructor(
    val lesson: Lesson, private val at: Int, private val line: Int, /** whose answer is being given; null — the scene itself */ private val answer: Option?,
    private val gone: Set<Option>, val board: Board?, val right: Int, private val missed: Boolean, val over: Boolean,
    /** Lines heard and said so far. */ val heard: Int, val said: Int,
) {
    private val scene: Scene get() = lesson.scenes[at]
    private val says: List<Say> get() = answer?.says ?: scene.says
    val say: Say get() = says[line]
    private val last: Boolean get() = line == says.size - 1
    /** The answer leads back to the same choice. */
    private val returns: Boolean get() = answer != null && (answer.aside || (scene.choice!!.test && !answer.right))

    /** What the player may say now; empty — there is only to listen on ([next]). */
    val options: List<Option> get() = if (over || !last || (answer != null && !returns)) emptyList() else scene.choice?.options?.filter { it !in gone } ?: emptyList()
    /** The question of the test, while it isn't answered. */
    val question: String? get() = if (options.isNotEmpty() && scene.choice?.test == true && answer != null) scene.says.last().text else null
    /** How far the lesson has gone, 0…1. */
    val part: Float get() = if (over) 1f else (at + line / says.size.toFloat() * .5f) / lesson.scenes.size

    fun next(): Talk = when {
        over || options.isNotEmpty() -> this
        !last -> to(at, line + 1, answer, gone)
        else -> leave(answer?.to ?: scene.to)
    }

    fun pick(o: Option): Talk {
        if (o !in options) return this
        val test = scene.choice!!.test
        val miss = missed || (test && !o.right)
        val points = right + if (test && o.right && !missed) 1 else 0
        if (o.says.isEmpty()) return copy(right = points, said = said + 1).leave(o.to ?: scene.to)
        return to(at, 0, o, gone + o, points, miss, said + 1)
    }

    private fun leave(label: String?): Talk {
        val i = if (label == null) at + 1 else lesson.scenes.indexOfFirst { it.label == label }
        return if (i !in lesson.scenes.indices) Talk(lesson, at, line, answer, gone, board, right, false, true, heard, said) else to(i, 0, null, emptySet(), miss = false)
    }
    private fun to(at: Int, line: Int, answer: Option?, gone: Set<Option>, right: Int = this.right, miss: Boolean = missed, said: Int = this.said): Talk {
        val s = (answer?.says ?: lesson.scenes[at].says)[line]
        return Talk(lesson, at, line, answer, gone, s.board ?: board, right, miss, false, heard + 1, said)
    }
    private fun copy(right: Int, said: Int) = Talk(lesson, at, line, answer, gone, board, right, missed, over, heard, said)

    companion object {
        /** No more than this many lines from each side, whatever the player asks about. */
        const val LINES = 10
        fun begin(l: Lesson) = Talk(l, 0, 0, null, emptySet(), l.scenes[0].says[0].board, 0, false, false, 1, 0)
    }
}
