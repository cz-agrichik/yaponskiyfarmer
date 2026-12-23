package angr.yaponskiyfarmer.core.school

import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.learn.Alphabet
import angr.yaponskiyfarmer.core.learn.Kana
import angr.yaponskiyfarmer.core.learn.Strand
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.JaWord

/** The teachers; the names and the pictures — Teachers in art, Texts in the app. [key] — how the scripts call them. */
enum class Teacher(val key: String) { DEER("олень"), MACAQUE("макака") }
enum class Mood { CALM, HAPPY, WONDER }

/** A word on the blackboard: Japanese ([ja], with the kiriji under it) or just a text. [mark] — in coloured chalk. */
class BoardWord(val text: String, val ja: JaWord?, val kiriji: String?, val mark: Boolean)
/** Words with a note under them: a translation. */
class BoardCell(val words: List<BoardWord>, val note: String?) {
    val japanese: Boolean get() = words.any { it.ja != null }
    /** What the voice reads. */
    val say: String get() = words.filter { it.ja != null }.joinToString("") { it.ja!!.text }
}
/** What is written on the blackboard, row by row. */
class Board(val rows: List<List<BoardCell>>)

/** One line of the teacher. [board] — the blackboard is wiped and written anew; null — it stays. */
class Say(val text: String, val mood: Mood, val board: Board?)

/**
 * What the player may say. In a test ([Choice.test]) [right] tells the right answer from the wrong ones; in a talk [aside] is a question
 * on the way: the teacher answers, and the choice comes back without it. Everything else leads on: to [to] or to the next scene.
 */
class Option(val text: String, val ja: BoardCell?, val right: Boolean, val aside: Boolean, val says: List<Say>, val to: String?)
class Choice(val test: Boolean, val options: List<Option>)
/** A few lines of the teacher and, perhaps, a choice after them. Without a choice — on to [to] or to the next scene. */
class Scene(val label: String?, val says: List<Say>, val choice: Choice?, val to: String?)

/** What has to be known before a lesson. */
sealed interface Need {
    fun met(s: Save): Boolean
    /** When the course gets there, counted in new things: first 46 signs, then a sign and a word in turn. */
    val time: Int get() = 0
    /** What the player has switched off at school asks for nothing. */
    class Lesson(val id: String) : Need { override fun met(s: Save) = id in s.lessons || !s.learns(Lessons.byId.getValue(id).strand) }
    /** So many hiragana signs. */
    class Signs(val n: Int) : Need { override fun met(s: Save) = have(s) >= n || !s.learns(Strand.HIRAGANA); fun have(s: Save) = Kana.of(Alphabet.HIRAGANA).count { it.text in s.signs }; override val time get() = if (n <= 46) n else 46 + 2 * (n - 46) }
    class Words(val n: Int) : Need { override fun met(s: Save) = s.words.size >= n || !s.learns(Strand.WORDS); override val time get() = 46 + 2 * n }
    /** So many kanji: they begin after the hiragana and go along with the words. */
    class Kanji(val n: Int) : Need { override fun met(s: Save) = s.kanji.size >= n || !s.learns(Strand.KANJI); override val time get() = 162 + 5 * n }
}

/** A lesson: a short talk with a teacher about one idea. [words] come first in the cards afterwards, [help] — where to read more. */
class Lesson(
    val id: String, val group: String, val title: String, val teacher: Teacher, val about: String,
    val needs: List<Need>, val words: List<String>, val help: List<String>, val scenes: List<Scene>,
) {
    fun open(s: Save) = needs.all { it.met(s) }
    /** The subject it belongs to. */
    val strand: Strand get() = if (group == Lessons.GRAMMAR) Strand.GRAMMAR else Strand.IDEAS
    val tests: Int get() = scenes.count { it.choice?.test == true }
}

/** All the lessons in the order they are given: by what they need, not by the file. A new one: a block in resources/lessons — the notation is described there. */
object Lessons {
    /** A file — a section of the school. */
    private val files = listOf("writing", "kanji", "grammar", "culture")
    const val GRAMMAR = "Грамматика"
    val all: List<Lesson> by lazy {
        val read = files.flatMap { parse(Lessons::class.java.getResourceAsStream("/lessons/$it.txt")!!.use { f -> f.readBytes().toString(Charsets.UTF_8) }) }
        val times = HashMap<String, Int>()
        fun time(l: Lesson): Int = times.getOrPut(l.id) { l.needs.maxOfOrNull { n -> if (n is Need.Lesson) time(read.firstOrNull { it.id == n.id } ?: error("${l.id}: нет урока ${n.id}")) else n.time } ?: 0 }
        read.sortedBy { time(it) }
    }
    val byId: Map<String, Lesson> by lazy { all.associateBy { it.id } }

    /** The lesson to go to now: the first one not taken yet whose needs are met; [k] — only of this subject. */
    fun next(s: Save, k: Strand? = null): Lesson? = all.firstOrNull { it.id !in s.lessons && (if (k == null) s.learns(it.strand) else it.strand == k) && it.open(s) }

    // ---------------------------------------------------------------- the notation

    fun parse(src: String): List<Lesson> {
        val out = ArrayList<Lesson>()
        var group = ""
        for (block in src.split(Regex("\\n(?=#)"))) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() && !it.trimStart().startsWith("//") }
            if (lines.isEmpty()) continue
            if (!lines[0].startsWith("## ")) { require(lines[0].startsWith("# ")) { "Урок без заголовка: ${lines[0]}" }; group = lines[0].drop(2).trim(); continue }
            val h = lines[0].drop(3).split(';', limit = 4).map { it.trim() }
            require(h.size == 4) { "В заголовке урока нужны четыре поля: ${lines[0]}" }
            fun field(name: String) = lines.firstOrNull { it.startsWith("= $name:") }?.substringAfter(':')?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()
            val teacher = Teacher.entries.firstOrNull { it.key == h[2] } ?: error("Нет такого учителя: ${h[2]}")
            out += Lesson(h[0], group, h[1], teacher, h[3], field("нужно").map(::need), field("слова"), field("статьи"), Script(h[0], lines.drop(1).filter { !it.startsWith("= ") }).scenes())
        }
        return out
    }

    private fun need(t: String): Need = when {
        t.startsWith("буквы:") -> Need.Signs(t.substringAfter(':').toInt())
        t.startsWith("слова:") -> Need.Words(t.substringAfter(':').toInt())
        t.startsWith("кандзи:") -> Need.Kanji(t.substringAfter(':').toInt())
        else -> Need.Lesson(t)
    }

    /** [ねこ !が います = кошка есть; ほん] — cells through «;», a note after «=», «!» before a word — coloured chalk, は{ха} — read it so. */
    fun row(text: String): List<BoardCell> = text.trim().removePrefix("[").removeSuffix("]").split(';').map { it.trim() }.filter { it.isNotEmpty() }.map { c ->
        val left = c.substringBefore(" = ").trim(); val note = c.substringAfter(" = ", "").trim().ifEmpty { null }
        BoardCell(left.split(Regex("\\s+")).map { w ->
            val mark = w.startsWith("!") && w.length > 1
            val t = w.removePrefix(if (mark) "!" else "")
            val bare = t.substringBefore('{'); val read = t.substringAfter('{', "").removeSuffix("}").ifEmpty { null }
            if (bare.none { isJapanese(it) }) BoardWord(bare, null, null, mark) else Ja.word(bare).let { BoardWord(it.text, it, read ?: it.kiriji, mark) }
        }, note)
    }
    private fun isJapanese(c: Char) = c in 'ぁ'..'ヿ' || c in '一'..'龯'

    private class Script(val id: String, val lines: List<String>) {
        private val out = ArrayList<Scene>()
        private var i = 0
        private var board: ArrayList<List<BoardCell>>? = null

        private fun fail(why: String): Nothing = error("Урок $id, «${lines.getOrNull(i) ?: "конец"}»: $why")

        /** Lines of the teacher and the board, at the given depth: 0 — the talk itself, 1 — an answer under an option. */
        private fun says(deep: Boolean): List<Say> = buildList {
            while (i < lines.size && lines[i].startsWith(" ") == deep) {
                val l = lines[i].trim()
                when {
                    l.startsWith("[") -> { val b = board ?: ArrayList<List<BoardCell>>().also { board = it }; row(l).let { if (it.isNotEmpty()) b += it } }
                    l.startsWith(":) ") -> add(say(l.drop(3), Mood.HAPPY))
                    l.startsWith(":o ") -> add(say(l.drop(3), Mood.WONDER))
                    l.startsWith(": ") -> add(say(l.drop(2), Mood.CALM))
                    else -> break
                }
                i++
            }
        }
        private fun say(text: String, mood: Mood) = Say(text.trim(), mood, board?.let { Board(it) }).also { board = null }

        fun scenes(): List<Scene> {
            while (i < lines.size) {
                var label: String? = null
                if (lines[i].startsWith("@ ")) { label = lines[i].drop(2).trim(); i++ }
                val says = ArrayList(says(false))
                var choice: Choice? = null; var to: String? = null
                val l = lines.getOrNull(i)
                when {
                    l == null || l.startsWith("@ ") -> {}
                    l.startsWith("-> ") -> { to = l.drop(3).trim(); i++ }
                    l.startsWith("? ") -> { says += say(l.drop(2), Mood.CALM); i++; choice = Choice(true, options('+', '-')) }
                    l.startsWith(">") -> choice = Choice(false, options('>', '>'))
                    else -> fail("непонятная строка")
                }
                if (board != null) fail("доска без реплики")
                if (says.isEmpty()) fail("сцена без реплик")
                out += Scene(label, says, choice, to)
            }
            return out
        }

        private fun options(a: Char, b: Char): List<Option> = buildList {
            while (i < lines.size && (lines[i][0] == a || lines[i][0] == b) && !lines[i].startsWith("->")) {
                val sign = lines[i][0]
                var t = lines[i].drop(1)
                val aside = sign == '>' && t.startsWith("?")
                if (aside) t = t.drop(1)
                val to = t.substringAfterLast(" -> ", "").trim().ifEmpty { null }
                t = (if (to != null) t.substringBeforeLast(" -> ") else t).trim()
                i++
                val says = if (i < lines.size && lines[i].startsWith(" ")) says(true) else emptyList()
                add(Option(t, if (t.startsWith("[")) row(t).single() else null, sign == '+', aside, says, to))
            }
        }
    }
}
