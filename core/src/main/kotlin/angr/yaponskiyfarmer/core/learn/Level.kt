package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.help.GrammarPoint
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons

/** What the level N5 is made of. [weight] — its share of the whole way, about as much work as it takes; together — 100. */
enum class Strand(val weight: Int) {
    HIRAGANA(10), KATAKANA(10), WORDS(35), GRAMMAR(10), PATTERNS(10), KANJI(15), IDEAS(10);
    companion object { /** What the game can teach already, in the order of the school's list. */ val taught = listOf(IDEAS, GRAMMAR, HIRAGANA, KATAKANA, KANJI, WORDS, PATTERNS) }
}

/** How much of a strand is behind. */
class Part(val strand: Strand, val done: Int, val all: Int) { val share: Float get() = if (all == 0) 0f else done / all.toFloat() }

/** Where the player is on the way to N5: signs, words, grammar and ideas together. */
object Level {
    fun part(k: Strand, s: Save): Part = when (k) {
        Strand.HIRAGANA -> Kana.of(Alphabet.HIRAGANA).let { l -> Part(k, l.count { it.text in s.signs }, l.size) }
        Strand.KATAKANA -> Kana.of(Alphabet.KATAKANA).let { l -> Part(k, l.count { it.text in s.signs }, l.size) }
        Strand.WORDS -> Part(k, Words.n5.count { it.id in s.words }, Words.n5.size)
        Strand.GRAMMAR -> Part(k, N5.grammar.count { learnt(it, s) }, N5.grammar.size)
        Strand.PATTERNS -> Part(k, Patterns.all.count { it.id in s.patterns }, Patterns.all.size)
        Strand.KANJI -> Part(k, Glyphs.all.count { it.text in s.kanji }, Glyphs.all.size)
        Strand.IDEAS -> ideas.let { l -> Part(k, l.count { it.id in s.lessons }, l.size) }
    }
    fun parts(s: Save): List<Part> = Strand.entries.map { part(it, s) }
    /** The whole way, 0…1. */
    fun share(s: Save): Float = parts(s).sumOf { (it.share * it.strand.weight).toDouble() }.toFloat() / Strand.entries.sumOf { it.weight }

    /** The talks that are not about grammar: writing, sounds, customs. */
    val ideas: List<Lesson> get() = Tongue.keep("ideas") { Lessons.all.filter { it.strand == Strand.IDEAS } }

    /** The lessons about a point of grammar; none — there is only an article so far. */
    fun lessons(g: GrammarPoint): List<Lesson> = byPoint[g.id].orEmpty()
    private val byPoint: Map<String, List<Lesson>> get() = Tongue.keep("points") { Lessons.all.flatMap { l -> l.help.filter { it.startsWith("g:") }.map { it.drop(2) to l } }.groupBy({ it.first }, { it.second }) }
    /** How many points have a lesson. */
    val withLessons: Int get() = N5.grammar.count { lessons(it).isNotEmpty() }
    fun learnt(g: GrammarPoint, s: Save): Boolean = lessons(g).let { l -> l.isNotEmpty() && l.all { it.id in s.lessons } }

    // ---------------------------------------------------------------- the lessons

    /** The lessons of the subjects chosen: what may be taken now, what has to wait — the nearest first — and what is over. They stand in no other order. */
    class Talks(val ready: List<Lesson>, val later: List<Lesson>, val done: List<Lesson>)
    fun talks(s: Save): Talks {
        val w = Ways.of(s); val l = Lessons.all.filter { s.learns(it.strand) || it.id in s.lessons }; val (done, rest) = l.partition { it.id in s.lessons }; val (ready, later) = rest.partition { it.open(s) }
        return Talks(ready.sortedByDescending { w.want(it.item) }, later.sortedBy { w.way(it.item).size }, done)
    }
}
