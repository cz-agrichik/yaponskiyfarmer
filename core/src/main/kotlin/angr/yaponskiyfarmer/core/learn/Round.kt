package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** What the player knows about a word: [level] 1…5, [due] — when to repeat (ms since 1970). No entry — not met yet. */
@Serializable
data class WordState(val level: Int = 1, val due: Long = 0)

sealed interface Card {
    val word: Word
    /** Meeting a new word. */
    class Intro(override val word: Word) : Card
    /** Four answers: kiriji → Russian, or the other way round. */
    class Choice(override val word: Word, val toRussian: Boolean, val options: List<Word>) : Card
    /** Put the word together from syllables; there are two extra ones. */
    class Build(override val word: Word, val tiles: List<String>) : Card
}

/** What goes into the rounds: the decks that are switched on and the words remembered in the reader. */
object Study {
    fun pool(s: Save): List<Word> = Words.decks.flatMap { d ->
        if (d.exam) { if (d.id in s.off) d.words.filter { it.id in s.wanted } else d.words } else d.words.filter { it.id in s.wanted || it.id in s.words }
    }
    /** Is there anything new to learn, and is the head not too full of half-learnt words? */
    fun room(s: Save): Boolean = pool(s).let { p -> p.any { it.id !in s.words } && p.count { (s.words[it.id]?.level ?: 9) <= 1 } < Balance.SHAKY_MAX }
    fun round(s: Save, now: Long, rnd: Random = Random.Default) = Round(pool(s), s.words, now, rnd, wanted = s.wanted, others = Words.n5)
}

/**
 * One round of cards: words that are due, new words (met, then asked twice), and — if there is room — words ahead of time.
 * A mistake takes nothing away: the card just comes back at the end of the round.
 */
class Round(
    private val deck: List<Word>, known: Map<String, WordState>, now: Long, private val rnd: Random = Random.Default,
    size: Int = Balance.ROUND,
    /** new words that go first (asked for in the reader) */ wanted: List<String> = emptyList(),
    /** where the wrong answers come from */ private val others: List<Word> = deck,
) {
    private enum class Kind { INTRO, NEW_FIRST, NEW_SECOND, DUE, EARLY, RETRY }
    private class Step(val card: Card, val kind: Kind)

    private val queue = ArrayDeque<Step>()
    private val states = HashMap(known)
    private var answered = false

    /** The words' progress after the answers so far. */
    val progress: Map<String, WordState> get() = HashMap(states)
    var done = 0; private set
    var earned = 0; private set
    val newWords = ArrayList<Word>()
    val card: Card? get() = queue.firstOrNull()?.card
    val left: Int get() = queue.size

    init {
        val met = deck.filter { it.id in known }
        val due = met.filter { known.getValue(it.id).due <= now }.sortedBy { known.getValue(it.id).due }
        val fresh = deck.filter { it.id !in known }.sortedBy { w -> wanted.indexOf(w.id).let { if (it < 0) Int.MAX_VALUE else it } }
        val shaky = met.count { known.getValue(it.id).level <= 1 }
        val room = if (fresh.isEmpty()) 0 else (Balance.SHAKY_MAX - shaky).coerceAtLeast(0)   // too many half-learnt words — no new ones
        val dueNow = due.take(if (room > 0) size - 2 else size)
        val news = fresh.take(minOf(Balance.NEW_PER_ROUND, (size - dueNow.size) / 2, room))
        val early = (met - due.toSet()).sortedBy { known.getValue(it.id).due }.take(size - dueNow.size - news.size * 2)

        for (pair in news.chunked(2)) {
            pair.forEach { queue += Step(Card.Intro(it), Kind.INTRO) }
            pair.shuffled(rnd).forEach { queue += Step(choice(it, true), Kind.NEW_FIRST) }
        }
        val old = dueNow.map { Step(ask(it), Kind.DUE) } + early.map { Step(ask(it), Kind.EARLY) }
        queue += old.shuffled(rnd)
        news.shuffled(rnd).forEach { queue += Step(choice(it, false), Kind.NEW_SECOND) }
    }

    /** The answer to the current question (once per card). Returns the kotodama earned. */
    fun answer(right: Boolean, now: Long): Int {
        val step = queue.first()
        check(step.card !is Card.Intro && !answered)
        answered = true
        val id = step.card.word.id
        val old = states[id]
        when (step.kind) {
            Kind.NEW_SECOND -> { states[id] = WordState(1, if (right) now + Balance.repeatAfter(1) else now); newWords += step.card.word }
            Kind.DUE -> {
                val level = ((old?.level ?: 1) + if (right) 1 else -1).coerceIn(1, Balance.LEVEL_MAX)
                states[id] = WordState(level, now + if (right) Balance.repeatAfter(level) else Balance.repeatAfter(1))
            }
            Kind.EARLY -> if (!right && old != null) states[id] = old.copy(due = now)
            Kind.INTRO, Kind.NEW_FIRST, Kind.RETRY -> {}
        }
        if (!right) {
            queue += Step(remake(step.card), Kind.RETRY)
            return 0
        }
        val gain = if (step.kind == Kind.DUE) Balance.KOTO_DUE else Balance.KOTO_ANSWER
        earned += gain
        return gain
    }

    /** On to the next card; false — the round is over. */
    fun next(): Boolean {
        check(answered || card is Card.Intro)
        queue.removeFirst()
        done++
        answered = false
        return queue.isNotEmpty()
    }

    private fun ask(w: Word): Card {
        val level = states[w.id]?.level ?: 1
        return when {
            level >= 2 && w.buildable && rnd.nextBoolean() -> build(w)
            level >= 2 -> choice(w, rnd.nextInt(3) == 0)
            else -> choice(w, rnd.nextBoolean())
        }
    }

    private fun remake(c: Card): Card = when (c) {
        is Card.Choice -> choice(c.word, c.toRussian)
        is Card.Build -> build(c.word)
        is Card.Intro -> c
    }

    /** The wrong answers come from the same theme first: «река» next to «гора», not to «вчера». */
    private fun choice(w: Word, toRussian: Boolean): Card {
        val wrong = others.filter { it.id != w.id && it.ru != w.ru && it.kiriji != w.kiriji }.shuffled(rnd).distinctBy { it.kiriji }.sortedBy { it.theme != w.theme }
        return Card.Choice(w, toRussian, (wrong.take(3) + w).shuffled(rnd))
    }

    private fun build(w: Word): Card {
        val extra = others.flatMap { it.syllables }.distinct().filter { it !in w.syllables }.shuffled(rnd)
            .sortedByDescending { s -> w.syllables.maxOf { t -> (if (s.first() == t.first()) 2 else 0) + if (s.last() == t.last()) 1 else 0 } }
        return Card.Build(w, (w.syllables + extra.take(2)).shuffled(rnd))
    }
}
