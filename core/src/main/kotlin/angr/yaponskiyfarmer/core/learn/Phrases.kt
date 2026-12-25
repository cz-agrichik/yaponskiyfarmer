package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.read.JaWord
import angr.yaponskiyfarmer.core.read.Particles
import angr.yaponskiyfarmer.core.read.Sentence
import angr.yaponskiyfarmer.core.read.Stories
import kotlin.random.Random

/** A sentence to practise; [lesson] — the lesson of grammar that explains it and lets it into the cards. [id] is the key of its progress: the text itself. */
class Phrase(val lesson: String, val sentence: Sentence) {
    val ru: String get() = sentence.ru
    val say: String get() = sentence.say
    /** The words without the dots. */
    val tiles: List<JaWord> = sentence.tokens.map { it.ja }.filter { !it.isMark }
    val id: String = tiles.joinToString("") { it.text }
    val words: List<Word> = sentence.tokens.mapNotNull { it.word }.distinct()
    /** Two sentences or a long one aren't put together from pieces. */
    val buildable: Boolean = tiles.size in 3..7 && sentence.tokens.dropLast(1).none { it.ja.text == "。" }

    /** What may change places: a word with what belongs to it up to its particle. The end of the sentence stays at the end. */
    private fun chunks(l: List<String>): Pair<List<List<String>>, List<String>> {
        val out = arrayListOf(ArrayList<String>())
        for (x in l) { out.last() += x; if (Particles.all[x]?.closes == true) out += ArrayList<String>() }
        return out.dropLast(1).sortedBy { it.joinToString(" ") } to out.last()
    }
    /** Is it the same sentence? 友達が村に来ます and 村に友達が来ます are both right. */
    fun same(order: List<JaWord>): Boolean = chunks(order.map { it.text }) == chunks(tiles.map { it.text })

    override fun toString() = "$id — $ru"
}

/** The sentences of the cards: resources/phrases/all.txt, written as the stories are; a section is a lesson. */
object Phrases {
    val all: List<Phrase> by lazy {
        Stories.parse(Data.text("phrases/all.txt")).flatMap { b -> b.sentences.map { Phrase(b.id, it) } }
    }
    val byId: Map<String, Phrase> by lazy { all.associateBy { it.id } }

    /** Its lesson is taken, and it is written with the letters learnt, like any word. */
    fun open(p: Phrase, s: Save) = p.lesson in s.lessons && p.tiles.all { Kana.written(it.kana, s) }
    /** What can come now: its lesson is taken and at most one word in it is new — that one is explained on the spot. Fewer new words — sooner. When words aren't learnt at all, nobody waits for them. */
    fun fresh(s: Save, n: Int): List<Phrase> = all.filter { it.id !in s.phrases && open(it, s) && it.words.all { w -> w.id in s.words || Gates.shut(w, s) == null } }.map { p -> p to p.words.count { it.id !in s.words } }.filter { it.second <= 1 || !s.learns(Strand.WORDS) }.sortedBy { it.second }.take(n).map { it.first }
    /** The words the open sentences are still waiting for. */
    fun wait(s: Save): Set<String> = all.filter { it.id !in s.phrases && open(it, s) }.flatMap { p -> p.words.map { it.id } }.filter { it !in s.words }.toSet()
}

sealed interface PhraseCard : Card {
    val phrase: Phrase
    override val strand: Strand get() = Strand.GRAMMAR
    override val key: String get() = phrase.id
    /** Meeting: the sentence word by word. */
    class Show(override val phrase: Phrase) : PhraseCard { override val look get() = true }
    /** What does it mean? */
    class Meaning(override val phrase: Phrase, val options: List<Phrase>) : PhraseCard
    /** Put it together from words; [tiles] — its own and two extra. */
    class Build(override val phrase: Phrase, val tiles: List<JaWord>) : PhraseCard
}

/** Makes the cards about sentences. */
class PhraseDealer(private val rnd: Random) {
    /** First — what it means, then — to put it together. */
    fun ask(p: Phrase, level: Int): PhraseCard = if (level <= 1 || !p.buildable) meaning(p) else build(p)

    /** The wrong ones are about the same things: with other words the answer would be seen from afar. */
    fun meaning(p: Phrase): PhraseCard {
        val near = Phrases.all.filter { it.id != p.id && it.ru != p.ru }.shuffled(rnd).distinctBy { it.ru }.sortedByDescending { x -> x.words.count { it in p.words } * 2 + (if (x.lesson == p.lesson) 1 else 0) }
        return PhraseCard.Meaning(p, (near.take(3) + p).shuffled(rnd))
    }

    fun build(p: Phrase): PhraseCard {
        if (!p.buildable) return meaning(p)
        val own = p.tiles.map { it.text }.toSet()
        // real words, not particles: with those another sentence could come out right
        val extra = Phrases.all.shuffled(rnd).sortedBy { it.lesson != p.lesson }.flatMap { x -> x.sentence.tokens.filter { it.word != null && it.word !in p.words } }.map { it.ja }.filter { it.text !in own }.distinctBy { it.text }
        return PhraseCard.Build(p, (p.tiles + extra.take(2)).shuffled(rnd))
    }
}
