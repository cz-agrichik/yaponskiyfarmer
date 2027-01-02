package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.read.*
import kotlin.random.Random

/** A word that may stand in a place of a pattern: [markup] — how it is written there, 私[わたし]; of a verb — only its stem. */
class Fill(val markup: String, val word: Word) {
    /** With the ending: 飲[の]み → 飲[の]みます, 飲[の]んで. */
    fun with(form: String?): String = if (form == null) markup else Patterns.ENDS.getValue(form).let { end -> if (end.startsWith("て")) melted(end) else markup + end }
    /** Before て the sound a verb of the first group ends with melts: 飲み → 飲んで, 待ち → 待って, 書き → 書いて. 食べる, 起きる and 来る have nothing to melt. */
    private fun melted(te: String): String {
        if (Ja.word(markup).kana + "る" == word.kana) return markup + te
        val (sound, voiced) = when (markup.last()) { 'み', 'び', 'に' -> "ん" to true; 'い', 'ち', 'り' -> "っ" to false; 'き' -> (if (word.kana == "いく") "っ" else "い") to false; 'ぎ' -> "い" to true; else -> return markup + te }
        return markup.dropLast(1) + sound + if (voiced) "で" + te.drop(1) else te
    }
}

/** A piece of a pattern. */
sealed interface Piece {
    /** Words and particles that are always the same. [closes] — here it ends a piece that may change places, though elsewhere it doesn't: 父と 公園に. */
    class Fixed(val token: Token, val closes: Boolean = false) : Piece
    /** A place for a word: [name] — as the translation calls it, [set] — which words fit, [form] — the ending of a verb or an adjective. */
    class Slot(val name: String, val set: String, val form: String?) : Piece
}

/**
 * A pattern of sentences: [кто] は [кем работает] です. It is learnt like a sign or a word, by the same four levels; the sentence itself is new every time,
 * made of the words the player has learnt already. The Japanese side — patterns/all.txt, what it means — the folder of the language (Meaning).
 */
class Pattern internal constructor(val id: String, val pieces: List<Piece>) {
    val slots: List<Piece.Slot> = pieces.filterIsInstance<Piece.Slot>()
    private val fixed: List<Token> = pieces.filterIsInstance<Piece.Fixed>().map { it.token }
    private val pair: String? = slots.map { it.set.removeSuffix(">") }.firstOrNull { it in Patterns.pairs }

    val title: String get() = Meaning.of(id).title
    /** What it can't do without: its own words and letters, and for every place — at least two words, or there is nothing to choose from. */
    internal val needs: List<Need> by lazy {
        val own = fixed.mapNotNull { it.word }.distinct().map { Need.One(it.item) }
        val kana = fixed.filter { it.word == null }.joinToString("") { it.ja.kana.filter { c -> c !in JaWord.MARKS } } + slots.mapNotNull { it.form }.joinToString("") { Patterns.letters(it) }
        fun some(l: List<Fill>) = Need.Some(minOf(2, l.size), l.map { it.word.item })
        val free = slots.map { it.set }.filter { it.removeSuffix(">") != pair }.distinct().map { some(Patterns.sets.getValue(it)) }
        val both = pair?.let { p -> Patterns.pairs.getValue(p).let { m -> listOf(if (slots.none { it.set == "$p>" }) some(m.keys.toList()) else Need.Any(m.map { (k, v) -> listOf(Need.One(k.word.item), some(v)) })) } }.orEmpty()
        Kana.signs(kana).map { Need.One(it.item) } + own + free + both
    }

    /**
     * A sentence of the words that are [known]. [keep] — words to leave in the places with these names, if they fit: to change one thing only. null — there are too few words.
     */
    fun make(rnd: Random, keep: Map<String, Word> = emptyMap(), known: (Word) -> Boolean): Phrase? {
        val put = HashMap<String, Fill>()
        fun pick(name: String, l: Collection<Fill>): Fill? = keep[name]?.let { w -> l.firstOrNull { it.word == w } } ?: l.filter { f -> known(f.word) && put.values.none { it.word == f.word } }.ifEmpty { null }?.random(rnd)
        pair?.let { p ->
            val m = Patterns.pairs.getValue(p); val both = slots.any { it.set == "$p>" }
            val key = pick(p, m.keys.filter { k -> !both || m.getValue(k).any { keep["$p>"] == it.word || (keep["$p>"] == null && known(it.word)) } }) ?: return null
            put[p] = key
            if (both) put["$p>"] = pick("$p>", m.getValue(key)) ?: return null
        }
        for (x in slots) if (x.name !in put) put[x.name] = pick(x.name, Patterns.sets.getValue(x.set)) ?: return null
        return fill(put)
    }
    private fun fill(put: Map<String, Fill>): Phrase {
        val words = put.mapValues { it.value.word }
        val tokens = pieces.map { p -> when (p) {
            is Piece.Fixed -> p.token.let { t -> if (t.word == null) t else Token(t.ja, Meaning.gloss(t.word), t.word, t.form, null) }
            is Piece.Slot -> put.getValue(p.name).let { f -> Token(Ja.word(f.with(p.form)), Meaning.gloss(f.word), f.word, p.form?.takeIf { it != "i" }?.let { Form.of(it) }, null) }
        } }
        return Phrase(this, words, Sentence(tokens, Meaning.of(id).say(words)))
    }
    /** All the sentences it can give: for the tests. */
    fun every(): Sequence<Phrase> {
        fun grow(l: List<Piece.Slot>, put: Map<String, Fill>): Sequence<Map<String, Fill>> {
            val x = l.firstOrNull() ?: return sequenceOf(put)
            if (x.name in put) return grow(l.drop(1), put)
            val set: Collection<Fill> = when {
                x.set.endsWith(">") -> Patterns.pairs.getValue(pair!!).getValue(put.getValue(pair))
                x.set == pair -> Patterns.pairs.getValue(pair).keys
                else -> Patterns.sets.getValue(x.set)
            }
            return set.asSequence().filter { f -> put.values.none { it.word == f.word } }.flatMap { grow(l.drop(1), put + (x.name to it)) }
        }
        return grow(slots.sortedBy { it.set.endsWith(">") }, emptyMap()).map(::fill)
    }
    override fun toString() = id
}

/** A sentence made by a [pattern]; [put] — what stands in its places. */
class Phrase(val pattern: Pattern, val put: Map<String, Word>, val sentence: Sentence) {
    val ru: String get() = sentence.ru
    val say: String get() = sentence.say
    /** The words without the dots. */
    val tiles: List<JaWord> = sentence.tokens.map { it.ja }.filter { !it.isMark }
    val text: String = tiles.joinToString("") { it.text }
    val words: List<Word> = sentence.tokens.mapNotNull { it.word }.distinct()
    /** Two sentences or a long one aren't put together from pieces. */
    val buildable: Boolean = tiles.size in 2..8 && sentence.tokens.dropLast(1).none { it.ja.text == "。" }

    /** The answer was [other], and it was wrong. Which words let the player down? None — the words are right, it is the pattern that isn't known. */
    fun missed(other: Phrase): List<Word> = if (other.pattern !== pattern) emptyList() else put.values.filter { it !in other.put.values }
    /** The same about a sentence put together from tiles: a word was left on the table and a strange one taken. */
    fun missed(order: List<JaWord>): List<Word> = order.map { it.text }.toSet().let { l -> sentence.tokens.filter { it.word != null && it.ja.text !in l }.mapNotNull { it.word } }

    /** The parts a long sentence falls into at its commas: how many words are in each. They stand in the order the things happen, and nothing wanders from one into another. */
    private val parts: List<Int> = ArrayList<Int>().also { l ->
        var n = 0; val t = sentence.tokens
        for ((i, x) in t.withIndex()) if (!x.ja.isMark) n++ else if (x.ja.text == "、" && t[i - 1].ja.text !in FREE) { l += n; n = 0 }
        l += n
    }
    private val loose: Set<String> = FREE + pattern.pieces.filterIsInstance<Piece.Fixed>().filter { it.closes }.map { it.token.ja.text }
    /** From here on all stays as it is: 見て もいいですか, 食べ に行きます. */
    private val tails: Set<String> = sentence.tokens.filter { it.form?.code in TAILS }.map { it.ja.text }.toSet()

    /** What may change places: a word with what belongs to it up to its particle. The end of the sentence stays at the end. */
    private fun chunks(l: List<String>): Pair<List<List<String>>, List<String>> {
        val out = arrayListOf(ArrayList<String>()); var tail = false
        for (x in l) { tail = tail || x in tails; out.last() += x; if (!tail && (Particles.all[x]?.closes == true || x in loose)) out += ArrayList<String>() }
        return out.dropLast(1).sortedBy { it.joinToString(" ") } to out.last()
    }
    private fun split(l: List<String>) = ArrayList<List<String>>().also { out -> var at = 0; for (n in parts) { out += l.drop(at).take(n); at += n } }
    /** Is it the same sentence? 友達が村に来ます and 村に友達が来ます are both right. */
    fun same(order: List<JaWord>): Boolean = order.size == tiles.size && split(order.map { it.text }).map(::chunks) == split(tiles.map { it.text }).map(::chunks)

    override fun toString() = "$text — $ru"
    private companion object { /** «Завтра», «вчера», «каждый день» stand without a particle and wander about the sentence. */ val FREE = setOf("昨日", "明日", "明後日", "毎日", "毎朝", "今晩", "今")
        val TAILS = setOf("te", "stem")
    }
}

object Patterns {
    /** The endings a place may ask for. What begins with て melts together with the verb: Fill.with. */
    internal val ENDS = mapOf("masu" to "ます", "masen" to "ません", "mashita" to "ました", "masendeshita" to "ませんでした", "mashou" to "ましょう", "tai" to "たい", "takunai" to "たくない", "stem" to "", "te" to "て", "teimasu" to "て|います",
        "i" to "い", "kunai" to "くない", "katta" to "かった", "kunakatta" to "くなかった", "hour" to "時[じ]")
    /** The letters an ending wants. */
    internal fun letters(form: String): String = Ja.word(ENDS.getValue(form)).kana.let { if (it.startsWith("て")) it + "でんっい" else it }
    private class File(val sets: Map<String, List<Fill>>, val pairs: Map<String, Map<Fill, List<Fill>>>, val patterns: List<Pair<String, String>>)
    private val file: File by lazy { read(Data.lines("patterns/all.txt")) }
    internal val sets get() = file.sets
    internal val pairs get() = file.pairs
    val all: List<Pattern> by lazy { file.patterns.map { (id, line) -> Pattern(id, line.split(Regex("\\s+")).map(::piece)) } }
    val byId: Map<String, Pattern> by lazy { all.associateBy { it.id } }
    /** All the words that may stand in some pattern. */
    val words: Set<Word> by lazy { (sets.values.flatten() + pairs.values.flatMap { m -> m.keys + m.values.flatten() }).map { it.word }.toSet() }

    /** In which patterns a word may stand and in which place. */
    private val places: Map<Word, List<Pair<Pattern, String>>> by lazy {
        all.flatMap { p -> p.slots.flatMap { x -> (sets[x.set] ?: pairs[x.set]?.keys ?: pairs.getValue(x.set.removeSuffix(">")).values.flatten()).map { it.word }.distinct().map { it to (p to x.name) } } }.groupBy({ it.first }, { it.second })
    }
    fun with(w: Word): List<Pair<Pattern, String>> = places[w].orEmpty()

    private fun piece(t: String): Piece = if (!t.startsWith("[")) Piece.Fixed(Stories.token(t.removeSuffix("+")), t.endsWith("+")) else {
        val (name, form) = t.removeSurrounding("[", "]").split(':').let { it[0] to it.getOrNull(1) }
        val set = name.substringBefore('#')
        require(set in sets || set.removeSuffix(">") in pairs) { "Нет набора $set" }; require(form == null || form in ENDS) { "Нет формы $form" }
        Piece.Slot(name, set, form)
    }
    private fun fill(t: String): Fill = t.trim().let { x -> x.substringBefore('{').let { ja -> Fill(ja, Words.find(x.substringAfter('{', "").removeSuffix("}").ifEmpty { Ja.word(ja).let { w -> "${w.text}:${w.kana}" } }, Ja.word(ja).kana)) } }
    private fun read(lines: List<String>): File {
        val sets = LinkedHashMap<String, List<Fill>>(); val pairs = LinkedHashMap<String, LinkedHashMap<Fill, List<Fill>>>(); val patterns = ArrayList<Pair<String, String>>()
        val later = ArrayList<Pair<String, List<String>>>()
        fun list(t: String): List<Fill> = t.split(';').map { it.trim() }.filter { it.isNotEmpty() }.flatMap { x -> if (x.startsWith("@")) sets[x.drop(1)] ?: list(later.first { it.first == x.drop(1) }.second.joinToString(";")) else listOf(fill(x)) }.distinctBy { it.word }
        var id: String? = null
        for (l in lines) when {
            l.startsWith("@") -> later += l.drop(1).substringBefore('=').trim() to listOf(l.substringAfter('='))
            l.startsWith("%") -> pairs[l.drop(1).trim()] = LinkedHashMap()
            l.startsWith("## ") -> id = l.drop(3).trim()
            id != null -> { patterns += id to l; id = null }
            else -> pairs.values.last()[fill(l.substringBefore(" = "))] = list(l.substringAfter(" = "))
        }
        for ((name, l) in later) sets[name] = list(l[0])
        return File(sets, pairs, patterns)
    }
}

/** What a pattern means in the player's language: the folder's patterns.txt and forms.txt. */
internal class Meaning(val title: String, private val template: String) {
    /** The translation with these words in the places. */
    fun say(put: Map<String, Word>): String = template.replace(PLACE) { m ->
        val (what, by) = m.groupValues[1] to m.groupValues[2].ifEmpty { null }
        // «согласовать с»: a place, or the kind itself — «мн»
        val tag = by?.let { b -> put[b]?.let { lexicon.getValue(it.id).tag } ?: b }
        if ('/' in what) agree(what, tag) else {
            val name = what.substringBefore('.'); val form = what.substringAfter('.', "")
            val entry = lexicon[(put[name] ?: error("$title: нет места $name")).id] ?: error("forms.txt: нет слова ${put[name]}")
            agree(if (form.isEmpty()) entry.base else entry.forms[form] ?: error("forms.txt: у слова «${entry.base}» нет формы $form"), tag)
        }
    }.replaceFirstChar { it.uppercase() }.replace(AFTER_DOT) { it.value.uppercase() }

    private fun agree(t: String, tag: String?): String = t.split('/').let { l -> if (l.size == 1) t else l.getOrNull(if (tag == null) 0 else KINDS.getValue(tag)) ?: error("forms.txt: «$t» не согласовать: $tag") }

    /** A word of the language: [tag] — what the others agree with. */
    class Entry(val tag: String, val base: String, val forms: Map<String, String>)
    companion object {
        private val PLACE = Regex("\\[([^\\]:]+)(?::([^\\]]+))?\\]")
        private val AFTER_DOT = Regex("(?<=\\. )\\p{L}")
        private val KINDS = mapOf("м" to 0, "ж" to 1, "с" to 2, "мн" to 3, "наст" to 0, "буд" to 1, "-" to 0)
        private val file get() = Tongue.keep("patterns") { Tongue.lines("patterns.txt") }
        private val all: Map<String, Meaning> get() = Tongue.keep("meanings") { file.chunkedById().associate { (h, l) -> h.substringBefore(';') to Meaning(h.substringAfter(';'), l) } }
        private fun List<String>.chunkedById() = indices.filter { this[it].startsWith("## ") }.map { this[it].drop(3) to this[it + 1] }
        /** What to call the places in the reference book. */
        private val names: Map<String, String> get() = Tongue.keep("places") { file.filter { it.startsWith("@") }.associate { it.drop(1).substringBefore('=').trim() to it.substringAfter('=').trim() } }
        private val lexicon: Map<String, Entry> get() = Tongue.keep("forms") {
            Tongue.lines("forms.txt").associate { l ->
                val f = l.substringAfter(" = ").split(';').map { it.trim() }
                Words.find(l.substringBefore(" = ").trim()).id to Entry(f[0], f[1], f.drop(2).associate { it.substringBefore(' ') to it.substringAfter(' ') })
            }
        }
        fun of(id: String) = all[id] ?: error("patterns.txt: нет шаблона $id")
        fun place(set: String) = names[set] ?: error("patterns.txt: не названо место $set")
        fun gloss(w: Word) = lexicon[w.id]?.base?.substringBefore('/') ?: error("forms.txt: нет слова $w (${w.kanji})")
    }
}
/** How the reference book calls the place. */
val Piece.Slot.label: String get() = Meaning.place(set)
/** What is added to the word there: ます; null — it stays as it is. */
val Piece.Slot.ending: JaWord? get() = form?.let { Patterns.ENDS.getValue(it) }?.ifEmpty { null }?.let { Ja.word(it) }

sealed interface PhraseCard : Card {
    val phrase: Phrase
    override val strand: Strand get() = Strand.PATTERNS
    override val key: String get() = phrase.pattern.id
    /** Meeting: the pattern and a sentence by it. */
    class Show(override val phrase: Phrase) : PhraseCard { override val look get() = true }
    /** What does it mean? */
    class Meaning(override val phrase: Phrase, val options: List<Phrase>) : PhraseCard
    /** Put it together from words; [tiles] — its own and two extra. */
    class Build(override val phrase: Phrase, val tiles: List<JaWord>) : PhraseCard
}

/** Makes the cards about sentences. [known] — may the word stand in them, [seen] — has the player met it at all, [met] — has he met the pattern? */
class PhraseDealer(private val rnd: Random, private val known: (Word) -> Boolean, private val met: (Pattern) -> Boolean, private val seen: (Word) -> Boolean = known) {
    constructor(rnd: Random, s: Save) : this(rnd, { it.item.settled(s) }, { it.id in s.patterns }, { it.id in s.words })
    /** A new sentence every time. */
    fun phrase(p: Pattern): Phrase = p.make(rnd, known = known) ?: p.make(rnd) { known(it) || seen(it) } ?: p.make(rnd) { true }!!
    /** A sentence with this very word, by any pattern the player has met: the word is trained where it is used. null — it fits nowhere yet. */
    fun about(w: Word): Phrase? = Patterns.with(w).filter { met(it.first) }.shuffled(rnd).firstNotNullOfOrNull { (p, place) -> p.make(rnd, mapOf(place to w), known)?.takeIf { w in it.words } }
    /** First — what it means, then — to put it together. [level] — of the pattern. */
    fun ask(p: Pattern, level: Int): PhraseCard = ask(phrase(p), level)
    fun ask(p: Phrase, level: Int): PhraseCard = if (level <= 1 || !p.buildable) meaning(p) else build(p)

    /** The wrong answers differ in one thing: another word in the same pattern, the same words in another one. So neither the words alone nor the ending alone are enough. */
    fun meaning(p: Phrase): PhraseCard {
        val out = ArrayList<Phrase>()
        fun add(x: Phrase?) { if (x != null && x.ru != p.ru && x.text != p.text && out.none { it.ru == x.ru }) out += x }
        val kin = Patterns.all.filter { q -> q !== p.pattern && met(q) && q.slots.isNotEmpty() && q.slots.any { it.name in p.put } }.shuffled(rnd)
        for (q in kin) if (out.size < 2) add(q.make(rnd, p.put, known))
        for (n in 0 until 30) if (out.size < 3) add(p.pattern.make(rnd, p.put - p.put.keys.random(rnd), known))
        // too few words yet: then any words, and then any patterns
        for (n in 0 until 30) if (out.size < 3) add(p.pattern.make(rnd, emptyMap()) { true })
        for (q in Patterns.all.shuffled(rnd)) if (out.size < 3) add(q.make(rnd) { true })
        return PhraseCard.Meaning(p, (out.take(3) + p).shuffled(rnd))
    }

    fun build(p: Phrase): PhraseCard {
        if (!p.buildable) return meaning(p)
        val own = p.tiles.map { it.text }.toSet()
        // real words, not particles: with those another sentence could come out right. Better of the same kind: something to choose between
        val near = p.pattern.slots.flatMap { x -> Patterns.sets[x.set].orEmpty() }.shuffled(rnd)
        val extra = (near.filter { known(it.word) } + Patterns.sets.values.flatten().shuffled(rnd).sortedBy { !known(it.word) }).filter { f -> p.words.none { it == f.word } }.map { Ja.word(it.markup) }.filter { it.text !in own }.distinctBy { it.text }
        return PhraseCard.Build(p, (p.tiles + extra.take(2)).shuffled(rnd))
    }
}
