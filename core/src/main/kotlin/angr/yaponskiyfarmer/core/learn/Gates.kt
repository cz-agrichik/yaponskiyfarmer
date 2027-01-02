package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons

/**
 * What waits for which lesson: «открывает» and «шаблоны» in the list of lessons, ru/lessons.txt. Until the lesson is taken, its signs, words and patterns don't come in the cards —
 * but for the few simplest words («без урока»), which are learnt just as words. What has come already stays in play. A thing no lesson speaks about waits for none.
 */
object Gates {
    private val signs: Map<String, List<Lesson>> get() = Tongue.keep("gates: signs") { index { _, t ->
        when (t) {
            "хирагана" -> Kana.of(Alphabet.HIRAGANA).map { it.text }
            "катакана" -> Kana.of(Alphabet.KATAKANA).map { it.text }
            "со значками" -> Kana.of(Alphabet.HIRAGANA).filter { it.kind == KanaKind.VOICED }.map { it.text }
            "сочетания" -> Kana.of(Alphabet.HIRAGANA).filter { it.kind == KanaKind.SMALL }.map { it.text }
            else -> listOfNotNull(Kana.byText[t]?.text)
        }
    } }
    private val words: Map<String, List<Lesson>> get() = Tongue.keep("gates: words") { index { l, t ->
        when {
            t == "долгота" -> Words.all.filter(::long).map { it.id }
            t.startsWith("колода:") -> Words.decks.first { it.id == t.substringAfter(':') }.words.map { it.id }
            t in SETS || t in Kana.byText || t.startsWith("кандзи:") -> emptyList()
            else -> listOf(Words.byId[t]?.id ?: error("${l.id}: нет слова $t"))
        } - l.free.toSet()
    } }
    private val kanji: Map<String, List<Lesson>> get() = Tongue.keep("gates: kanji") { index { l, t -> if (t.startsWith("кандзи:")) Glyphs.steps.firstOrNull { it.title == t.substringAfter(':') }?.list?.map { it.text } ?: error("${l.id}: нет раздела $t") else emptyList() } }
    private val patterns: Map<String, List<Lesson>> get() = Tongue.keep("gates: patterns") { Lessons.all.flatMap { l -> l.patterns.map { (Patterns.byId[it] ?: error("${l.id}: нет шаблона $it")).id to l } }.groupBy({ it.first }, { it.second }) }
    private fun index(of: (Lesson, String) -> List<String>): Map<String, List<Lesson>> = Lessons.all.flatMap { l -> l.opens.flatMap { t -> of(l, t) }.distinct().map { it to l } }.groupBy({ it.first }, { it.second })
    /** A long vowel or a pause: in kiriji it is the colon and the doubled letter. */
    internal fun long(w: Word) = ':' in w.kiriji || 'っ' in w.kana || 'ッ' in w.kana

    fun of(x: Sign): List<Lesson> = signs[x.text].orEmpty()
    fun of(w: Word): List<Lesson> = words[w.id].orEmpty()
    fun of(g: Glyph): List<Lesson> = kanji[g.text].orEmpty()
    fun of(p: Pattern): List<Lesson> = patterns[p.id].orEmpty()

    /** The lesson that has to come before it; null — it may come. A subject that isn't studied stands before nothing. */
    fun shut(x: Sign, s: Save): Lesson? = of(x).firstOrNull { closed(it, s) }
    fun shut(w: Word, s: Save): Lesson? = of(w).firstOrNull { closed(it, s) }
    fun shut(g: Glyph, s: Save): Lesson? = of(g).firstOrNull { closed(it, s) }
    fun shut(p: Pattern, s: Save): Lesson? = of(p).firstOrNull { closed(it, s) }
    private fun closed(l: Lesson, s: Save) = !l.item.settled(s)

    /** How many words a lesson holds, all in all. */
    fun held(l: Lesson): Int = words.values.count { l in it }
    private val SETS = setOf("хирагана", "катакана", "со значками", "сочетания")
}
