package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.write.Shapes
import kotlin.math.ln
import kotlin.random.Random

enum class Sort { SIGN, WORD, KANJI, PATTERN, LESSON }

/** One thing to learn, of whatever sort. [key] — under what its progress lies in the save. */
data class Item(val sort: Sort, val key: String, val strand: Strand) {
    fun met(s: Save): Boolean = if (sort == Sort.LESSON) key in s.lessons else states(s).containsKey(key)
    fun learnt(s: Save): Boolean = if (sort == Sort.LESSON) key in s.lessons else states(s)[key]?.learnt == true
    /** Learnt — or not studied at all: nobody waits for what the player has switched off. */
    fun settled(s: Save): Boolean = learnt(s) || !s.learns(strand) || (sort == Sort.WORD && !Study.wanted(key, s))
    private fun states(s: Save) = when (sort) { Sort.SIGN -> s.signs; Sort.WORD -> s.words; Sort.KANJI -> s.kanji; else -> s.patterns }
}
val Sign.item get() = Item(Sort.SIGN, text, alphabet.strand)
val Word.item get() = Item(Sort.WORD, id, Strand.WORDS)
val Glyph.item get() = Item(Sort.KANJI, text, Strand.KANJI)
val Pattern.item get() = Item(Sort.PATTERN, id, Strand.PATTERNS)
val angr.yaponskiyfarmer.core.school.Lesson.item get() = Item(Sort.LESSON, id, strand)

/** What has to be learnt before a thing may come. */
sealed interface Need {
    fun met(s: Save): Boolean
    class One(val item: Item) : Need { override fun met(s: Save) = item.settled(s) }
    /** At least [n] of them, whichever: words for a place in a pattern. */
    class Some(val n: Int, val of: List<Item>) : Need { override fun met(s: Save) = left(s) <= 0; fun left(s: Save) = n - of.count { it.settled(s) } }
    /** One of these ways: «пить» with two drinks or «читать» with two things to read. */
    class Any(val ways: List<List<Need>>) : Need { override fun met(s: Save) = ways.any { w -> w.all { it.met(s) } } }
    /** So many of the subject, no matter which: when a talk is about all of them. */
    class Count(val strand: Strand, val n: Int) : Need {
        override fun met(s: Save) = !s.learns(strand) || have(s) >= n
        fun have(s: Save) = when (strand) { Strand.WORDS -> s.words; Strand.KANJI -> s.kanji; else -> s.signs.filterKeys { Kana.byText[it]?.alphabet == strand.alphabet } }.count { it.value.learnt }
    }
}

/**
 * The order of learning. There is no list of it anywhere: a thing may come when everything it stands on is learnt ([needs]), and which of those that may come now goes first
 * depends on what we are going to. [View.goals] are the lessons and the patterns that are the nearest; what lies on the way to them comes before the rest.
 * So «я — студент» pulls 私 and 学生, and those pull が, く and せ. Two players go by different ways: Save.seed.
 */
object Ways {
    val all: List<Item> get() = Tongue.keep("items") { Kana.all.map { it.item } + Words.n5.map { it.item } + Glyphs.all.map { it.item } + Patterns.all.map { it.item } + Lessons.all.map { it.item } }
    private val needs: Map<Item, List<Need>> get() = Tongue.keep("needs") { (all + Words.all.map { it.item }).distinct().associateWith(::ask) }
    fun needs(x: Item): List<Need> = needs.getValue(x)

    private fun ask(x: Item): List<Need> = when (x.sort) {
        Sort.SIGN -> Kana.byText.getValue(x.key).let { k -> Gates.of(k).map { Need.One(it.item) } + Kana.before(k).map { Need.One(it.item) } }
        Sort.WORD -> Words.byId.getValue(x.key).let { w -> Gates.of(w).map { Need.One(it.item) } + Kana.signs(w.kana).map { Need.One(it.item) } }
        Sort.KANJI -> Glyphs.byText.getValue(x.key).let { g -> Gates.of(g).map { Need.One(it.item) } + Glyphs.before(g) }
        Sort.PATTERN -> Patterns.byId.getValue(x.key).let { p -> Gates.of(p).map { Need.One(it.item) } + p.needs }
        Sort.LESSON -> Lessons.byId.getValue(x.key).needs
    }

    private var last: View? = null
    /** What can be said about this save; the last one is kept: the screen and the course ask about it again and again, and nothing that happens on the farm changes it. */
    fun of(s: Save): View { last?.let { if (it.code == Tongue.code && same(it.s, s)) return it }; return View(s, Tongue.code).also { last = it } }
    /** Is the same learnt in both, and do they want the same? */
    internal fun same(a: Save, b: Save) = a === b || (a.signs === b.signs && a.words === b.words && a.kanji === b.kanji && a.patterns === b.patterns && a.lessons === b.lessons && a.plan === b.plan && a.off === b.off && a.wanted === b.wanted && a.seed == b.seed)

    /** The same number for the same player and thing, 0…1. */
    private fun luck(x: Item, s: Save) = Random(s.seed * 1_000_003L + x.key.hashCode() * 31L + x.sort.ordinal).nextFloat().coerceIn(.0001f, .9999f)

    class View internal constructor(val s: Save, internal val code: String) {
        /** All that is still to be learnt before a thing, near and far; [more] — so many more, no matter which (Need.Count). */
        class Way(val items: Set<Item>, val more: Int) { val size get() = items.size + more }
        private val ways = HashMap<Item, Way>()

        fun open(x: Item): Boolean = needs(x).all { it.met(s) }
        fun way(x: Item): Way {
            ways[x]?.let { return it }
            ways[x] = NONE   // the needs go in no circles: PlanTest
            return join(needs(x)).also { ways[x] = it }
        }
        private fun join(l: List<Need>): Way { val parts = l.filter { !it.met(s) }.map(::path); return Way(parts.flatMapTo(LinkedHashSet()) { it.items }, parts.maxOfOrNull { it.more } ?: 0) }
        private fun path(n: Need): Way = when (n) {
            is Need.One -> with(n.item)
            // the nearest of them; of two equally near — the one this player is luckier with
            is Need.Some -> n.of.filter { !it.settled(s) }.map { it to with(it) }.sortedBy { (i, w) -> w.size - luck(i, s) }.take(n.left(s)).let { l -> Way(l.flatMapTo(LinkedHashSet()) { it.second.items }, l.maxOfOrNull { it.second.more } ?: 0) }
            is Need.Any -> n.ways.map(::join).minBy { it.size }
            is Need.Count -> Way(emptySet(), n.n - n.have(s))
        }
        private fun with(x: Item) = way(x).let { w -> Way(w.items + x, w.more) }

        /** Where we are going now: to speak, that is to the nearest sentence or lesson of grammar that can't come yet, — and besides to the nearest of all the other lessons and patterns. */
        val goals: List<Item> by lazy {
            val l = (Lessons.all.map { it.item } + Patterns.all.map { it.item }).filter { s.learns(it.strand) && !it.met(s) && !open(it) }.sortedBy { way(it).size * (.75f + luck(it, s) / 2) }
            (listOfNotNull(l.firstOrNull { it.strand == Strand.GRAMMAR || it.strand == Strand.PATTERNS }) + l).distinct().take(Balance.GOALS.size)
        }
        private val pull: Map<Item, Float> by lazy { HashMap<Item, Float>().also { m -> goals.forEachIndexed { i, g -> for (x in way(g).items + g) m[x] = (m[x] ?: 0f) + Balance.GOALS[i] } } }

        /** How much a letter is wanted: in how many words it is missing. The fewer others a word lacks, the more it counts. */
        private val letters: Map<String, Float> by lazy {
            val m = HashMap<String, Float>()
            for (w in Study.pool(s)) if (w.id !in s.words) { val lack = Kana.signs(w.kana).filter { !it.item.settled(s) }; for (x in lack) m[x.text] = (m[x.text] ?: 0f) + (if (w.first) 2f else 1f) / (lack.size * lack.size) }
            val most = m.values.maxOrNull() ?: 1f
            m.mapValues { it.value / most }
        }
        /** How much it is wanted by itself, 0…1, and on the way to the goals. */
        fun want(x: Item): Float = (pull[x] ?: 0f) + when (x.sort) {
            Sort.SIGN -> letters[x.key] ?: .05f
            // the first forty, then those that can be put into a sentence at once
            Sort.WORD -> Words.byId.getValue(x.key).let { if (it.first) 1f else if (it in Patterns.words) .6f else .2f }
            Sort.KANJI -> 3f / (2 + (Shapes.of(x.key[0])?.strokes?.size ?: 9))
            Sort.PATTERN -> .5f
            Sort.LESSON -> 1f
        }

        /** What may come next of these: all it stands on is learnt. In no order. */
        fun ready(l: List<Item>): List<Item> = l.filter { s.learns(it.strand) && !it.met(s) && open(it) }
        /** The next new one: the more it is wanted, the likelier; for the same save it is always the same. null — nothing may come. */
        fun next(l: List<Item>): Item? {
            val ready = ready(l)
            // two that look alike don't go side by side: the other one waits till the first is learnt
            return (ready.filterNot(::confusing).ifEmpty { ready }).maxByOrNull { x -> want(x).let { ln(luck(x, s)) / (it * it) } }
        }
        private fun confusing(x: Item): Boolean = when (x.sort) {
            Sort.SIGN -> Kana.alike(Kana.byText.getValue(x.key)).any { s.signs[it]?.learnt == false }
            Sort.KANJI -> Glyphs.alike(Glyphs.byText.getValue(x.key)).any { s.kanji[it.text]?.learnt == false }
            else -> false
        }

        /** Nothing of these may come, because a lesson goes first: that lesson, or the one before it. null — it isn't lessons that are missing. */
        fun lesson(l: List<Item>): Item? = l.filter { s.learns(it.strand) && !it.met(s) }.map { it to way(it) }.filter { (_, w) -> w.more == 0 && w.items.isNotEmpty() && w.items.all { it.sort == Sort.LESSON } }
            .maxByOrNull { want(it.first) }?.second?.items?.firstOrNull { open(it) }
        /** The same, but other things are missing, too: a lesson somewhere on the way. For the note at a subject that waits. */
        fun far(l: List<Item>): Item? = l.filter { s.learns(it.strand) && !it.met(s) }.minByOrNull { way(it).size }?.let { way(it).items.firstOrNull { x -> x.sort == Sort.LESSON } }
    }
    private val NONE = View.Way(emptySet(), 0)
}
