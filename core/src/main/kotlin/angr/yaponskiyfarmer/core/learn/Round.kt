package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * What the player knows about a sign, a word, a kanji or a pattern of sentences: [level] 1…4, the fourth — learnt. No entry — not met yet.
 * [due] — when the level was reached (ms since 1970); nobody reads it so far, it is for the repetition by time that comes later.
 */
@Serializable
data class WordState(val level: Int = 1, val due: Long = 0) { val learnt: Boolean get() = level >= Balance.LEARNT }

/** One card of a round. [key] — whose progress it moves, among those of the [strand]. */
sealed interface Card {
    val strand: Strand
    val key: String
    /** Something to look at or to try: no answer is wanted. */
    val look: Boolean get() = false
}

sealed interface WordCard : Card {
    val word: Word
    override val strand: Strand get() = Strand.WORDS
    override val key: String get() = word.id
    /** Meeting a new word. */
    class Intro(override val word: Word) : WordCard { override val look get() = true }
    /** Four answers: kiriji → Russian, or the other way round. */
    class Choice(override val word: Word, val toRussian: Boolean, val options: List<Word>) : WordCard
    /** Put the word together from its letters, picked out of others (Balance.tiles). */
    class Build(override val word: Word, val tiles: List<String>) : WordCard
}

/** The words that may come: the decks that are switched on and the words remembered in the reader. */
object Study {
    fun pool(s: Save): List<Word> = Words.decks.flatMap { d ->
        if (d.exam) { if (d.id in s.off) d.words.filter { it.id in s.wanted } else d.words } else d.words.filter { it.id in s.wanted || it.id in s.words }
    }

    /** Does the player want it: its deck is on, or it was asked for by itself. */
    fun wanted(id: String, s: Save): Boolean = id in s.wanted || Words.deckOf(id).let { it.exam && it.id !in s.off }

    /** The new words that may come now: written with the letters learnt and not waiting for a lesson. */
    fun ready(s: Save): List<Word> = pool(s).filter { it.id !in s.words && Ways.of(s).open(it.item) }
    /** The next new word: first what was asked for, then what is wanted most on the way we go (Ways). */
    fun next(s: Save): Word? = ready(s).let { l -> s.wanted.firstNotNullOfOrNull { id -> l.firstOrNull { it.id == id } } ?: Ways.of(s).next(l.map { it.item })?.let { Words.byId.getValue(it.key) } }
    /** The words that could come already, if not for a lesson. */
    fun waiting(s: Save): List<Word> = pool(s).filter { it.id !in s.words && Kana.written(it.kana, s) && Gates.shut(it, s) != null }
}

/** Makes the cards about words. */
class WordDealer(private val rnd: Random, /** where the wrong answers come from */ private val others: List<Word> = Words.n5, /** is it written with the letters learnt? Such go first */ private val written: (String) -> Boolean = { true }) {
    /** The higher the level, the harder the question: to recognise, to recall, to put together. */
    fun ask(w: Word, level: Int): WordCard = if (level <= 1) choice(w, true) else if (level == 2 || !w.buildable) choice(w, false) else build(w)

    /** The wrong answers come from the same theme first: «река» next to «гора», not to «вчера». */
    fun choice(w: Word, toRussian: Boolean): WordCard {
        val wrong = others.filter { it.id != w.id && it.ru != w.ru && it.kiriji != w.kiriji }.shuffled(rnd).distinctBy { it.kiriji }.sortedBy { (if (toRussian || written(it.kana)) 0 else 2) + (if (it.theme == w.theme) 0 else 1) }
        return WordCard.Choice(w, toRussian, (wrong.take(3) + w).shuffled(rnd))
    }

    /** The extra letters: known ones, better those that sound alike. */
    fun build(w: Word): WordCard {
        val own = w.letters.map(Kiriji::of)
        val extra = others.flatMap { it.letters }.distinct().filter { it !in w.letters && it != "ー" && it != "っ" && it != "ッ" && (it[0] >= 'ァ') == (w.kana[0] >= 'ァ') }.shuffled(rnd)
            .sortedByDescending { x -> (if (written(x)) 10 else 0) + Kiriji.of(x).let { s -> own.filter { it.isNotEmpty() && s.isNotEmpty() }.maxOf { t -> (if (s.first() == t.first()) 2 else 0) + if (s.last() == t.last()) 1 else 0 } } }
        return WordCard.Build(w, (w.letters + extra.take(Balance.tiles(w.letters.size) - w.letters.size)).shuffled(rnd))
    }
}

/**
 * One round: [size] cards about signs, words, kanji and sentences of the [subjects], all mixed. Each next card is chosen when the one before is over.
 * What is not learnt yet is in play (Course.play) and comes again and again until it is; there is a limit to how many things are in play at once,
 * and a new one enters when there is room. Nothing waits for its time.
 */
class Round(private var s: Save, val subjects: List<Strand>, private val rnd: Random = Random.Default, val size: Int = s.cards) {
    private val sign = SignDealer(rnd) { it.text in s.signs }
    private val word = WordDealer(rnd) { Kana.written(it, s) }
    private val glyph = GlyphDealer(rnd, Glyphs.both(s)) { it in s.kanji }
    private val phrase = PhraseDealer(rnd, { it.item.settled(s) || (s.words[it.id]?.level ?: 0) >= Balance.FAMILIAR }, { it.id in s.patterns }, { it.id in s.words })

    /** When each thing was on the table last, by the number of the card. */
    private val seen = HashMap<String, Int>()
    /** The kanji already asked what they mean or how they are read: the next time they are written. */
    private val quizzed = HashSet<String>()
    private var quiz = false
    /** Whose turn it is: every kind gains by its share (Course.shares) at each card and pays a whole one when it comes. */
    private val credit = Kin.entries.associateWith { rnd.nextFloat() }.toMutableMap()   // a round begins at any place of the pattern: on the whole the shares come out right
    private var answered = false
    /** What has to come right after this card. */
    private var then: Card? = null

    var done = 0; private set
    var earned = 0; private set
    /** What was met in this round… */
    val newSigns = ArrayList<Sign>()
    val newWords = ArrayList<Word>()
    val newGlyphs = ArrayList<Glyph>()
    val newPhrases = ArrayList<Phrase>()
    /** …and how many things were learnt for good. */
    var learnt = 0; private set
    var card: Card? = null; private set
    val needsAnswer: Boolean get() = card?.look == false

    init {
        // the round before was over (or left) right between showing and tracing: that comes first
        subjects.filter { it.alphabet != null || it == Strand.KANJI }.firstNotNullOfOrNull { k -> Course.play(k, s).entries.firstOrNull { it.value.level <= Ladder.SHOWN }?.let { k to it.key } }?.let { (k, key) -> then = ask(k, key, Ladder.SHOWN) }
        card = pick()
    }

    // ---------------------------------------------------------------- which card is next

    private fun id(k: Strand, key: String) = "$k $key"
    private class Way(val weight: Float, val make: () -> Card)

    private fun pick(): Card? {
        if (done >= size) return null
        val shares = Course.shares(s, subjects)
        val ways = shares.keys.associateWith { ways(it) }
        val can = shares.keys.filter { shares.getValue(it) > 0 && ways.getValue(it).isNotEmpty() }
        val sum = can.sumOf { shares.getValue(it).toDouble() }.toFloat()
        for (k in can) credit[k] = credit.getValue(k) + shares.getValue(k) / sum
        then?.let { then = null; pay(Kin.of(it.strand)); return it }
        can.maxByOrNull { credit.getValue(it) + rnd.nextFloat() * .2f }?.let { pay(it); return draw(ways.getValue(it)) }
        // nothing the rule asks for is ready: then what was on the table a moment ago, then — whatever there is
        val asked = shares.keys.filter { shares.getValue(it) > 0 }
        return early(asked) ?: asked.flatMap { it.strands.toList() }.filter { it in subjects && Course.room(it, s) > 0 }.firstNotNullOfOrNull { Course.fresh(it, s, subjects) } ?: ways.values.flatten().ifEmpty { null }?.let { draw(it) } ?: early(shares.keys)
    }
    private fun pay(k: Kin) { credit[k] = credit.getValue(k) - 1 }

    /** What may come of this kind now: the longer a thing was away, the likelier it is. */
    private fun ways(kin: Kin): List<Way> = kin.strands.filter { it in subjects }.flatMap { k ->
        val play = Course.play(k, s)
        val out = play.filter { (key, _) -> ago(k, key) > BETWEEN }.map { (key, w) -> Way(ago(k, key).toFloat()) { ask(k, key, w.level) } }
        // on the last card a sign isn't shown: it has to be traced at once
        val new = if (Course.room(k, s) > 0 && (done < size - 1 || kin == Kin.WORDS || kin == Kin.PHRASES)) Course.fresh(k, s, subjects) else null
        // while there is room, every second card brings a new one: so the play fills up as far as the player allows
        if (new == null) out else out + Way(out.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)) { new }
    }
    private fun ago(k: Strand, key: String) = seen[id(k, key)]?.let { done - it } ?: (BETWEEN + 3)
    private fun early(kins: Collection<Kin>): Card? = kins.flatMap { it.strands.toList() }.filter { it in subjects }.flatMap { k -> Course.play(k, s).map { (key, w) -> Triple(k, key, w.level) } }.maxByOrNull { ago(it.first, it.second) }?.let { ask(it.first, it.second, it.third) }
    private fun draw(ways: List<Way>): Card {
        var x = rnd.nextFloat() * ways.sumOf { it.weight.toDouble() }.toFloat()
        for (w in ways) { x -= w.weight; if (x < 0) return w.make() }
        return ways.last().make()
    }

    private fun ask(k: Strand, key: String, level: Int): Card = when (k) {
        // what is below is learnt through what is above: a word already recognised is asked in a sentence, if there is a pattern for it
        Strand.WORDS -> Words.byId.getValue(key).let { w -> (if (Strand.PATTERNS in subjects && (level == Balance.FAMILIAR || level > Balance.FAMILIAR && rnd.nextBoolean())) phrase.about(w) else null)?.let { phrase.ask(it, s.patterns.getValue(it.pattern.id).level) } ?: word.ask(w, level) }
        Strand.KANJI -> Glyphs.byText.getValue(key).let { g -> quiz = level > Ladder.SHOWN && key !in quizzed; if (level <= Ladder.SHOWN) GlyphCard.Trace(g) else if (quiz) glyph.quiz(g) else glyph.write(g) }
        Strand.HIRAGANA, Strand.KATAKANA -> sign.ask(Kana.byText.getValue(key), level)
        else -> phrase.ask(Patterns.byId.getValue(key), level)
    }

    // ---------------------------------------------------------------- the answers

    private fun states(k: Strand) = when (k) { Strand.HIRAGANA, Strand.KATAKANA -> s.signs; Strand.WORDS -> s.words; Strand.KANJI -> s.kanji; else -> s.patterns }
    private fun level(c: Card) = states(c.strand)[c.key]?.level ?: 0
    private fun set(c: Card, level: Int, now: Long) = set(c.strand, c.key, level, now)
    private fun set(k: Strand, key: String, level: Int, now: Long) {
        val was = states(k)[key]?.level ?: 0; if (level == was) return
        val m = states(k) + (key to WordState(level, now))
        s = when (k) { Strand.HIRAGANA, Strand.KATAKANA -> s.copy(signs = m); Strand.WORDS -> s.copy(words = m); Strand.KANJI -> s.copy(kanji = m); else -> s.copy(patterns = m) }
        if (level >= Balance.LEARNT) learnt++
    }
    private fun earn(n: Int): Int { earned += n; return n }

    /**
     * The answer to the current question (once per card). [slips] — the lives lost while writing; with [right] = false none is left.
     * [missed] — the words a wrong sentence failed by (Phrase.missed). Returns the petals earned.
     */
    fun answer(right: Boolean, now: Long, slips: Int = 0, missed: List<Word> = emptyList()): Int {
        val c = card!!; val was = level(c)
        check(!c.look && !answered)
        answered = true
        return when (c) {
            is SignCard.Write, is GlyphCard.Write -> {
                quizzed -= c.key
                val level = Ladder.after(was, right, slips); set(c, level, now)
                if (level == Ladder.SHOWN) then = if (c is SignCard) SignCard.Trace(c.sign) else GlyphCard.Trace((c as GlyphCard).glyph)   // «всё, обводим»
                if (right) earn((if (c is GlyphCard) Balance.KOTO_WRITE_KANJI else Balance.KOTO_WRITE) * Balance.prize(slips) / 100) else 0
            }
            // what a kanji means and how it is read moves no level: the writing does
            is GlyphCard -> { if (right) quizzed += c.key; if (right) earn(Balance.KOTO_ANSWER) else 0 }
            // a sentence is not only about its pattern
            is PhraseCard -> {
                val own = if (s.learns(Strand.WORDS)) c.phrase.words.filter { it.id in s.words } else emptyList()
                if (right) {
                    set(c, (was + 1).coerceAtMost(Balance.LEARNT), now)
                    for (w in own) s.words.getValue(w.id).level.let { if (it in Balance.FAMILIAR until Balance.LEARNT) set(Strand.WORDS, w.id, it + 1, now) }
                    // the kanji were read: next they are written
                    for (t in c.phrase.tiles) quizzed += Glyphs.unaided(t, s)
                    earn(Balance.KOTO_ANSWER)
                } else {
                    // the words are to blame — they go down and the pattern stays; a learnt one is in play again
                    val weak = own.filter { it in missed }
                    for (w in weak) set(Strand.WORDS, w.id, (s.words.getValue(w.id).level - 1).coerceAtLeast(1), now)
                    if (weak.isEmpty()) set(c, (was - 1).coerceAtLeast(1), now)
                    0
                }
            }
            // words and pairs of kana: up or down by one
            else -> { set(c, (was + if (right) 1 else -1).coerceIn(1, Balance.LEARNT), now); if (right) earn(Balance.KOTO_ANSWER) else 0 }
        }
    }

    /** On to the next card. What was only shown or traced goes up here: it can't be done wrong. Returns the petals earned. */
    fun next(now: Long): Int {
        val c = card!!
        check(answered || c.look)
        var gain = 0
        if (c.look) {
            if (level(c) == 0) {
                set(c, 1, now)
                when (c) { is SignCard -> newSigns += c.sign; is WordCard -> newWords += c.word; is GlyphCard -> newGlyphs += c.glyph; is PhraseCard -> newPhrases += c.phrase }
                if (c is SignCard.Meet) { gain = Balance.KOTO_MEET; if (c.sign.writable) then = SignCard.Trace(c.sign) }
                if (c is GlyphCard.Meet) { gain = Balance.KOTO_MEET; then = GlyphCard.Trace(c.glyph) }
            } else { if (level(c) == Ladder.SHOWN) set(c, Ladder.TRACED, now); gain = Balance.KOTO_TRACE }
        }
        seen[id(c.strand, c.key)] = done
        if (c is PhraseCard) for (w in c.phrase.words) seen[id(Strand.WORDS, w.id)] = done
        done++
        answered = false
        card = pick()
        return earn(gain)
    }

    /** The answers so far — in the save. */
    fun into(to: Save): Save = to.copy(signs = s.signs, words = s.words, kanji = s.kanji, patterns = s.patterns, wanted = s.wanted.filter { it !in s.words })

    private companion object {
        /** Cards between two questions about the same thing. */
        const val BETWEEN = 2
    }
}
