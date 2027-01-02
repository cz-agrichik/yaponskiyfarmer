package angr.yaponskiyfarmer.core.school

import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.learn.*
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

/** One line of the teacher. [board] — the blackboard is wiped and written anew; null — it stays. [aloud] — the same with the marks for the voice (Speech). */
class Say(val text: String, val mood: Mood, val board: Board?, val aloud: String = text)

/**
 * What the player may say. In a test ([Choice.test]) [right] tells the right answer from the wrong ones; in a talk [aside] is a question
 * on the way: the teacher answers, and the choice comes back without it. Everything else leads on: to [to] or to the next scene.
 */
class Option(val text: String, val ja: BoardCell?, val right: Boolean, val aside: Boolean, val says: List<Say>, val to: String?)
class Choice(val test: Boolean, val options: List<Option>)
/** «What is your name?»: what the player says and where it leads — if the name is given and if it isn't. */
class Ask(val told: Pair<String, String>, val secret: Pair<String, String>)
/** A few lines of the teacher and, perhaps, a choice or the question about the name after them. Without them — on to [to] or to the next scene. */
class Scene(val label: String?, val says: List<Say>, val choice: Choice?, val to: String?, val ask: Ask? = null)

/**
 * A lesson: a short talk with a teacher about one thing that practice alone won't explain. [needs] — what it stands on: the words of its sentences, the talks it refers to.
 * [opens] — what doesn't come before it, except [free]; [patterns] — the sentences it explains (see Gates). [brings] — the words and [terms] — the notions that are new here: nobody may use them earlier.
 * [words] come first in the cards afterwards, [help] — where to read more.
 */
class Lesson(
    val id: String, val group: String, val title: String, val teacher: Teacher, val about: String,
    val needs: List<Need>, val words: List<String>, val help: List<String>, val scenes: List<Scene>, val opens: List<String> = emptyList(), val free: List<String> = emptyList(),
    val patterns: List<String> = emptyList(), val brings: List<String> = emptyList(), val terms: List<String> = emptyList(),
) {
    fun open(s: Save) = needs.all { it.met(s) }
    /** All that is said in it and written on the board. */
    internal val lines: List<Say> get() = scenes.flatMap { c -> c.says + c.choice?.options.orEmpty().flatMap { it.says } }
    /** The subject it belongs to. */
    val strand: Strand get() = Lessons.strand(group)
    val tests: Int get() = scenes.count { it.choice?.test == true }
}

/** All the lessons of the player's language: ru/lessons.txt, the talks themselves are in ru/lessons. How to write both is said there. They stand in no order: see Ways. */
object Lessons {
    const val GRAMMAR = "Грамматика"
    private const val MEETING = "Знакомство"
    private val plan: List<Lesson> get() = Tongue.keep("lessons") { parse(Tongue.text("lessons.txt"), listOf("hello", "writing", "kanji", "grammar", "culture").joinToString("\n") { Tongue.text("lessons/$it.txt") }) }
    val all: List<Lesson> get() = Tongue.keep("lessons: all") { plan.filter { it.group != MEETING } }
    val byId: Map<String, Lesson> get() = Tongue.keep("lessons: by id") { all.associateBy { it.id } }
    /** Not a lesson but the first meeting with the teacher: nothing is taught there, so it isn't on the list. Goes before everything ([Save.met]). */
    val hello: Lesson get() = Tongue.keep("lessons: hello") { plan.single { it.group == MEETING } }

    /** The lessons that may be taken now, in no order; [k] — only of this subject. */
    fun ready(s: Save, k: Strand? = null): List<Lesson> = all.filter { it.id !in s.lessons && (if (k == null) s.learns(it.strand) else it.strand == k) && it.open(s) }
    /** The one that leads to where we are going. */
    fun next(s: Save, k: Strand? = null): Lesson? = ready(s, k).let { l -> Ways.of(s).let { w -> l.maxByOrNull { w.want(it.item) } } }

    /** Has the player been told about it? [term] — one of the notions of the lessons («понятия»). If no lesson speaks about it, or the lessons are off, it isn't a secret. */
    fun explained(term: String, s: Save): Boolean = all.none { term in it.terms && !it.item.settled(s) }

    // ---------------------------------------------------------------- the notation

    /** [plan] — what the lessons are and what hangs on them, [talks] — what is said in them. */
    fun parse(plan: String, talks: String): List<Lesson> {
        val scenes = blocks(talks) { it.startsWith("//") }.associate { it[0].drop(3).trim() to it.drop(1) }
        fun head(l: List<String>) = l[0].drop(3).split(';', limit = 4).map { it.trim() }
        fun fields(l: List<String>) = l.drop(1).associate { it.substringBefore(':').trim() to it.substringAfter(':').trim() }
        val entries = blocks(plan) { it.startsWith("#") && !it.startsWith("## ") }
        val strands = entries.associate { head(it)[0] to strand(fields(it)["раздел"].orEmpty()) }
        val out = entries.map { lines ->
            val h = head(lines)
            require(h.size == 4) { "В заголовке урока нужны четыре поля: ${lines[0]}" }
            val fields = fields(lines)
            (fields.keys - FIELDS).firstOrNull()?.let { error("Урок ${h[0]}: непонятная строка «$it»") }
            fun list(name: String) = fields[name].orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
            val teacher = Teacher.entries.firstOrNull { it.key == h[2] } ?: error("Нет такого учителя: ${h[2]}")
            val talk = scenes[h[0]] ?: error("Урок ${h[0]} есть в плане, а разговора в lessons нет")
            Lesson(h[0], fields["раздел"] ?: error("Урок ${h[0]}: без раздела"), h[1], teacher, h[3], list("ждёт").map { need(it, strands) ?: error("Урок ${h[0]}: нет урока $it") } + list("знать").map { Need.One(known(it) ?: error("Урок ${h[0]}: нечего знать под именем $it")) }, list("слова"), list("статьи"), Script(h[0], talk).scenes(), list("открывает"), list("без урока"), list("шаблоны"), list("вводит"), list("понятия"))
        }
        (scenes.keys - out.map { it.id }.toSet()).firstOrNull()?.let { error("Разговор $it есть в lessons, а в плане его нет") }
        return out
    }
    private val FIELDS = setOf("раздел", "ждёт", "знать", "вводит", "понятия", "открывает", "без урока", "шаблоны", "слова", "статьи")
    /** The pieces that begin with «## », without the remarks. */
    private fun blocks(src: String, remark: (String) -> Boolean): List<List<String>> {
        val out = ArrayList<ArrayList<String>>()
        for (l in src.lines().map { it.trimEnd() }) if (l.isNotEmpty() && !remark(l.trimStart())) { if (l.startsWith("## ")) out += arrayListOf(l) else (out.lastOrNull() ?: error("Строка раньше первого урока: $l")) += l }
        return out
    }

    internal fun strand(group: String) = if (group == GRAMMAR) Strand.GRAMMAR else Strand.IDEAS
    private fun need(t: String, strands: Map<String, Strand>): Need? = when {
        t.startsWith("буквы:") -> Need.Count(Strand.HIRAGANA, t.substringAfter(':').toInt())
        t.startsWith("слова:") -> Need.Count(Strand.WORDS, t.substringAfter(':').toInt())
        t.startsWith("кандзи:") -> Need.Count(Strand.KANJI, t.substringAfter(':').toInt())
        else -> strands[t]?.let { Need.One(Item(Sort.LESSON, t, it)) }
    }
    /** か — a letter, 山 — a kanji, 山:やま or neko — a word, шаблон:it-is — a pattern. */
    internal fun known(t: String): Item? = Kana.byText[t]?.item ?: Words.byId[t]?.item ?: (if (t.startsWith("шаблон:")) Patterns.byId[t.substringAfter(':')]?.item else if (':' in t) Words.look(t)?.item else Glyphs.byText[t]?.item)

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
        private fun say(text: String, mood: Mood) = Say(Speech.seen(text.trim()), mood, board?.let { Board(it) }, text.trim()).also { board = null }

        fun scenes(): List<Scene> {
            while (i < lines.size) {
                var label: String? = null
                if (lines[i].startsWith("@ ")) { label = lines[i].drop(2).trim(); i++ }
                val says = ArrayList(says(false))
                var choice: Choice? = null; var to: String? = null; var ask: Ask? = null
                val l = lines.getOrNull(i)
                when {
                    l == null || l.startsWith("@ ") -> {}
                    l.startsWith("-> ") -> { to = l.drop(3).trim(); i++ }
                    l.startsWith("* ") -> { val (a, b) = l.drop(2).split(" | ").map { x -> x.substringBefore(" -> ").trim() to x.substringAfter(" -> ").trim() }; ask = Ask(a, b); i++ }
                    l.startsWith("? ") -> { says += say(l.drop(2), Mood.CALM); i++; choice = Choice(true, options('+', '-')) }
                    l.startsWith(">") -> choice = Choice(false, options('>', '>'))
                    else -> fail("непонятная строка")
                }
                if (board != null) fail("доска без реплики")
                if (says.isEmpty()) fail("сцена без реплик")
                out += Scene(label, says, choice, to, ask)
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
