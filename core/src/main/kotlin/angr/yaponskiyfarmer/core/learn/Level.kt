package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.help.GrammarPoint
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons

/** What the level N5 is made of. [weight] — its share of the whole way, about as much work as it takes; together — 100. */
enum class Strand(val weight: Int) {
    HIRAGANA(10), KATAKANA(10), WORDS(35), GRAMMAR(20), KANJI(15), IDEAS(10);
    companion object { /** What the game can teach already, in the order of the school's list. */ val taught = listOf(IDEAS, HIRAGANA, KATAKANA, KANJI, WORDS, GRAMMAR) }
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
        Strand.KANJI -> Part(k, Glyphs.all.count { it.text in s.kanji }, Glyphs.all.size)
        Strand.IDEAS -> ideas.let { l -> Part(k, l.count { it.id in s.lessons }, l.size) }
    }
    fun parts(s: Save): List<Part> = Strand.entries.map { part(it, s) }
    /** The whole way, 0…1. */
    fun share(s: Save): Float = parts(s).sumOf { (it.share * it.strand.weight).toDouble() }.toFloat() / Strand.entries.sumOf { it.weight }

    /** The talks that are not about grammar: writing, sounds, customs. */
    val ideas: List<Lesson> by lazy { Lessons.all.filter { it.strand == Strand.IDEAS } }

    /** The lessons about a point of grammar; none — there is only an article so far. */
    fun lessons(g: GrammarPoint): List<Lesson> = byPoint[g.id].orEmpty()
    private val byPoint: Map<String, List<Lesson>> by lazy { Lessons.all.flatMap { l -> l.help.filter { it.startsWith("g:") }.map { it.drop(2) to l } }.groupBy({ it.first }, { it.second }) }
    /** How many points have a lesson. */
    val withLessons: Int get() = N5.grammar.count { lessons(it).isNotEmpty() }
    fun learnt(g: GrammarPoint, s: Save): Boolean = lessons(g).let { l -> l.isNotEmpty() && l.all { it.id in s.lessons } }

    // ---------------------------------------------------------------- the road

    /** A stop on the way: a lesson or a group of signs behind it. */
    sealed interface Stop {
        val strand: Strand
        class Talk(val lesson: Lesson) : Stop { override val strand get() = lesson.strand }
        /** The signs learnt after the lesson [gate] and before the next one that signs wait for. */
        class Signs(val alphabet: Alphabet, val gate: String, val signs: List<Sign>) : Stop { override val strand get() = alphabet.strand }
        /** The kanji one lesson opens. */
        class Kanji(val gate: String) : Stop { override val strand get() = Strand.KANJI; val list: List<Glyph> = Glyphs.steps.filter { it.gate == gate }.flatMap { it.list } }
    }
    /** Lessons and signs in the order the course gives them; the words go along all the way. */
    val road: List<Stop> by lazy {
        // the signs go in their order: a new stop begins at the first one that waits for another lesson
        val signs = Alphabet.entries.flatMap { a ->
            var gate = -1
            Kana.order.getValue(a).groupBy { x -> val l = Gates.last(x); if (l.strand == Strand.GRAMMAR) l.id else { gate = maxOf(gate, Lessons.all.indexOf(l)); Lessons.all[gate].id } }.map { (g, l) -> g to Stop.Signs(a, g, l) }
        }.toMap()
        val after = signs + Glyphs.steps.map { it.gate }.distinct().associateWith { Stop.Kanji(it) }
        Lessons.all.flatMap { listOfNotNull(Stop.Talk(it), after[it.id]) }
    }
    /** The road of the subjects chosen at school. */
    fun road(s: Save): List<Stop> = road.filter { s.learns(it.strand) }
    fun done(x: Stop, s: Save): Boolean = when (x) { is Stop.Talk -> x.lesson.id in s.lessons; is Stop.Signs -> x.signs.all { it.text in s.signs }; is Stop.Kanji -> x.list.all { it.text in s.kanji } }
}
