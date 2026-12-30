package angr.yaponskiyfarmer.core.school

/** One line of the chat: the teacher's or the player's ([mine]). [ja] — the player answered in Japanese. [aloud] — what the voices say: all of the teacher's line, and of the player's — only the Japanese. */
class Line(val mine: Boolean, val text: String, val ja: BoardCell? = null, aloud: String? = null) {
    val aloud: List<Spoken> = if (mine) ja?.let { listOf(Spoken(it.say, true, it.words.joinToString(" ") { w -> w.kiriji ?: w.text }.replace(":", ""))) }.orEmpty() else Speech.parts(aloud ?: text)
}

/**
 * A lesson being played: which line is said now and what may be answered. Nothing changes inside — every step gives a new Talk,
 * so the screen just shows the current one. [log] — everything said so far by both, the last line is the current one; [board] — what is
 * on the blackboard, [right] — tests passed at the first try, [name] — how to address the player; empty — not known.
 */
class Talk private constructor(
    val lesson: Lesson, private val at: Int, private val line: Int, /** whose answer is being given; null — the scene itself */ private val answer: Option?,
    private val gone: Set<Option>, val board: Board?, val right: Int, private val missed: Boolean, val over: Boolean, val log: List<Line>, val name: String,
) {
    private val scene: Scene get() = lesson.scenes[at]
    private val says: List<Say> get() = answer?.says ?: scene.says
    val say: Say get() = says[line]
    private val last: Boolean get() = line == says.size - 1
    /** The answer leads back to the same choice. */
    private val returns: Boolean get() = answer != null && (answer.aside || (scene.choice!!.test && !answer.right))

    /** The teacher wants to know the name: [tell]. */
    val ask: Ask? get() = if (over || !last || answer != null) null else scene.ask
    /** What the player may say now; empty — there is only to listen on ([next]) or to give the name ([ask]). */
    val options: List<Option> get() = if (over || !last || (answer != null && !returns)) emptyList() else scene.choice?.options?.filter { it !in gone } ?: emptyList()
    /** The question of the test, while it isn't answered. */
    val question: String? get() = if (options.isNotEmpty() && scene.choice?.test == true && answer != null) called(scene.says.last().text, name) else null
    /** How far the lesson has gone, 0…1. */
    val part: Float get() = if (over) 1f else (at + line / says.size.toFloat() * .5f) / lesson.scenes.size
    /** Lines heard and said so far. */
    val heard: Int get() = log.count { !it.mine }
    val said: Int get() = log.count { it.mine }

    fun next(): Talk = when {
        over || options.isNotEmpty() || ask != null -> this
        !last -> to(at, line + 1, answer, gone)
        else -> leave(answer?.to ?: scene.to)
    }

    fun pick(o: Option): Talk {
        if (o !in options) return this
        val test = scene.choice!!.test
        val miss = missed || (test && !o.right)
        val points = right + if (test && o.right && !missed) 1 else 0
        val said = copy(points, log + Line(true, called(o.text, name), o.ja))
        return if (o.says.isEmpty()) said.leave(o.to ?: scene.to) else said.to(at, 0, o, gone + o, miss)
    }

    /** The answer to [ask]: the name, or an empty one — it stays a secret. */
    fun tell(name: String): Talk {
        val a = ask ?: return this
        val n = name.trim()
        val (text, to) = if (n.isEmpty()) a.secret else a.told
        return copy(right, log + Line(true, called(text, n)), n).leave(to)
    }

    private fun leave(label: String?): Talk {
        val i = if (label == null) at + 1 else lesson.scenes.indexOfFirst { it.label == label }
        return if (i !in lesson.scenes.indices) Talk(lesson, at, line, answer, gone, board, right, false, true, log, name) else to(i, 0, null, emptySet(), miss = false)
    }
    private fun to(at: Int, line: Int, answer: Option?, gone: Set<Option>, miss: Boolean = missed): Talk {
        val s = (answer?.says ?: lesson.scenes[at].says)[line]
        return Talk(lesson, at, line, answer, gone, s.board ?: board, right, miss, false, log + Line(false, called(s.text, name), null, called(s.aloud, "")), name)      // the name is only shown: it isn't given to the phone's voice (the privacy policy)
    }
    private fun copy(right: Int, log: List<Line>, name: String = this.name) = Talk(lesson, at, line, answer, gone, board, right, missed, over, log, name)

    companion object {
        /** No more than this many lines from each side, whatever the player asks about. */
        const val LINES = 10
        fun begin(l: Lesson, name: String = ""): Talk = l.scenes[0].says[0].let { Talk(l, 0, 0, null, emptySet(), it.board, 0, false, false, listOf(Line(false, called(it.text, name.trim()), null, called(it.aloud, ""))), name.trim()) }

        /** In the scripts: «Проходите{, имя}, садитесь» — «Проходите, Аня-сан, садитесь», and if the name isn't known — «Проходите, садитесь»; {имя} — the bare name. */
        fun called(text: String, name: String) = text.replace("{, имя}", if (name.isEmpty()) "" else ", $name-сан").replace("{имя}", name)
    }
}
