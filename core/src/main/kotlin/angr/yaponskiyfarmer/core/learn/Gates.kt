package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons

/**
 * What waits for which lesson: «открывает» in the study plan, plan/lessons.txt. Until the lesson is taken, its signs and words don't come in the cards — but for the few
 * simplest ones («без урока»), which are learnt just as words. What has come already stays in play.
 */
object Gates {
    private val signs: Map<String, List<Lesson>> by lazy { index { l, t ->
        when (t) {
            "хирагана" -> Kana.of(Alphabet.HIRAGANA).map { it.text }
            "катакана" -> Kana.of(Alphabet.KATAKANA).map { it.text }
            "со значками" -> Kana.of(Alphabet.HIRAGANA).filter { it.kind == KanaKind.VOICED }.map { it.text }
            "сочетания" -> Kana.of(Alphabet.HIRAGANA).filter { it.kind == KanaKind.SMALL }.map { it.text }
            else -> listOfNotNull(Kana.byText[t]?.text)
        }
    } }
    private val words: Map<String, List<Lesson>> by lazy { index { l, t ->
        when {
            t == "долгота" -> Words.all.filter { ':' in it.kiriji || 'っ' in it.kana || 'ッ' in it.kana }.map { it.id }
            t.startsWith("колода:") -> Words.decks.first { it.id == t.substringAfter(':') }.words.map { it.id }
            t in SETS || t in Kana.byText || t.startsWith("кандзи:") -> emptyList()
            else -> listOf(Words.byId[t]?.id ?: error("${l.id}: нет слова $t"))
        } - l.free.toSet()
    } }
    private fun index(of: (Lesson, String) -> List<String>): Map<String, List<Lesson>> = Lessons.all.flatMap { l -> l.opens.flatMap { t -> of(l, t) }.distinct().map { it to l } }.groupBy({ it.first }, { it.second })

    /** The lesson that opens a step of the kanji (kanji/learn.txt). */
    fun ofStep(title: String): Lesson = Lessons.all.single { "кандзи:$title" in it.opens }
    fun of(x: Sign): List<Lesson> = signs[x.text].orEmpty()
    fun of(w: Word): List<Lesson> = words[w.id].orEmpty()
    /** The last of the lessons a sign waits for. */
    fun last(x: Sign): Lesson = of(x).maxBy { Lessons.all.indexOf(it) }

    /** The lesson that has to come before it; null — it may come. A subject that isn't studied stands before nothing. */
    fun shut(x: Sign, s: Save): Lesson? = of(x).firstOrNull { closed(it, s) }
    fun shut(w: Word, s: Save): Lesson? = of(w).firstOrNull { closed(it, s) }
    private fun closed(l: Lesson, s: Save) = l.id !in s.lessons && s.learns(l.strand)

    /** How many words a lesson holds, all in all. */
    fun held(l: Lesson): Int = words.values.count { l in it }
    private val SETS = setOf("хирагана", "катакана", "со значками", "сочетания")
}
