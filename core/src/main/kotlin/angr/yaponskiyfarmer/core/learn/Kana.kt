package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.write.Shapes
import kotlin.random.Random

enum class Alphabet { HIRAGANA, KATAKANA }
/** Plain signs, signs with the voicing marks, pairs with a small や ゆ よ. */
enum class KanaKind { PLAIN, VOICED, SMALL }

/** One sign to learn: か, が or きゃ. [text] is the key of its progress. [ask] — the sound as a task: some signs sound the same. */
class Sign(val text: String, val alphabet: Alphabet, val kind: KanaKind, val row: Int, val hint: String?) {
    val sound: String = Kiriji.of(text)
    val ask: String get() = Kana.aloud[Kana.hira(text)] ?: sound
    /** Pairs are only read: their parts are written already. */
    val writable: Boolean get() = text.length == 1 && Shapes.of(text[0]) != null
    override fun toString() = "$text $sound"
}

object Kana {
    private val table = Data.sections("kana/table.txt")
    private fun left(l: String) = l.substringBefore(" = ")
    private fun right(l: String) = l.substringAfter(" = ").substringBefore(" < ")
    /** The rows of the table; «-» — an empty place. */
    val rows: List<String> = table.getValue("основные").map(::left)
    /** The rows with the marks and what they are made of: がぎぐげご — かきくけこ. */
    val voiced: List<Pair<String, String>> = table.getValue("со значками").map { left(it) to it.substringAfter(" < ") }
    /** What the small ゃ ゅ ょ stand after. */
    val small: List<String> = table.getValue("сочетания").joinToString("").map { "$it" }
    /** Every sign and how it reads in kiriji; the small ones; the sounds of borrowed words. */
    internal val sounds: Map<Char, String> = (table.getValue("основные") + table.getValue("со значками")).flatMap(::pairs).toMap()
    internal val smallSounds: Map<Char, String> = table.getValue("маленькие").flatMap(::pairs).toMap()
    internal val foreign: Map<String, String> = table.getValue("гости").associate { left(it) to right(it) }
    /** How to name a sign whose sound another one has, too. */
    internal val aloud: Map<String, String> = table.getValue("вслух").associate { left(it) to right(it) }
    private fun pairs(l: String): List<Pair<Char, String>> {
        val signs = left(l); val says = right(l).split(' ')
        require(signs.length == says.size) { "kana/table.txt: знаков ${signs.length}, а чтений ${says.size}: $l" }
        return signs.toList().zip(says).filter { it.first != '-' }
    }
    /** Katakana as hiragana and the other way round. */
    fun hira(s: String) = s.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
    fun kata(s: String) = s.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")

    private val hints: Map<Char, String> by lazy { Data.lines("kana/hints.txt").associate { it[0] to it.drop(2).trim() } }

    val all: List<Sign> by lazy {
        Alphabet.entries.flatMap { a ->
            fun t(s: String) = if (a == Alphabet.HIRAGANA) s else kata(s)
            var row = 0
            rows.flatMap { r -> row++; r.filter { it != '-' }.map { c -> t("$c").let { Sign(it, a, KanaKind.PLAIN, row, hints[it[0]]) } } } +
                voiced.flatMap { (r, _) -> row++; r.map { Sign(t("$it"), a, KanaKind.VOICED, row, null) } } +
                small.flatMap { c -> row++; "ゃゅょ".map { Sign(t("$c$it"), a, KanaKind.SMALL, row, null) } }
        }
    }
    val byText: Map<String, Sign> by lazy { all.associateBy { it.text } }
    fun of(a: Alphabet) = all.filter { it.alphabet == a }
    fun plain(a: Alphabet) = all.filter { it.alphabet == a && it.kind == KanaKind.PLAIN }

    /** The order of learning: plan/kana.txt. The pairs go last. */
    val order: Map<Alphabet, List<Sign>> by lazy {
        val f = Data.sections("plan/kana.txt")
        mapOf(Alphabet.HIRAGANA to "хирагана", Alphabet.KATAKANA to "катакана").mapValues { (a, name) ->
            f.getValue(name).joinToString("").map { byText.getValue("$it") } +
                f.getValue("сочетания").joinToString("").flatMap { c -> "ゃゅょ".map { v -> byText.getValue("$c$v".let { if (a == Alphabet.HIRAGANA) it else kata(it) }) } }
        }
    }

    /** を is a piece of grammar, not a letter of words: it waits for its lesson aside and doesn't hold up the others. */
    private fun aside(x: Sign, s: Save) = Gates.shut(x, s)?.strand == Strand.GRAMMAR
    /** The next [n] signs to learn. Empty — the alphabet is over, or a lesson goes first ([waits]). */
    fun next(a: Alphabet, s: Save, n: Int): List<Sign> = order.getValue(a).filter { it.text !in s.signs && !aside(it, s) }.take(n).takeWhile { Gates.shut(it, s) == null }
    /** The lesson the next sign waits for: its id. */
    fun waits(a: Alphabet, s: Save): String? = order.getValue(a).firstOrNull { it.text !in s.signs && !aside(it, s) }?.let { Gates.shut(it, s) }?.id
    fun any(a: Alphabet, s: Save) = of(a).any { it.text in s.signs }
    /** Katakana begins when all the hiragana has come, the pairs, too — or when it isn't studied. */
    fun grounded(s: Save) = !s.learns(Strand.HIRAGANA) || of(Alphabet.HIRAGANA).all { it.text in s.signs || aside(it, s) }
    /** The alphabet to go on with: hiragana, then katakana; one that waits for a lesson gives way to the other. */
    fun current(s: Save) = Alphabet.entries.firstOrNull { next(it, s, 1).isNotEmpty() } ?: Alphabet.entries.firstOrNull { a -> of(a).any { it.text !in s.signs } } ?: Alphabet.HIRAGANA

    /** Can the player read this kana already? っ counts with its big つ, ー needs no learning, きゃ is a sign of its own. */
    fun readable(kana: String, s: Save): Boolean = kana.isNotEmpty() && kana.indices.all { i ->
        when (val c = kana[i]) {
            'ー' -> true
            'っ' -> "つ" in s.signs; 'ッ' -> "ツ" in s.signs
            'ゃ', 'ゅ', 'ょ', 'ャ', 'ュ', 'ョ' -> i > 0 && "${kana[i - 1]}$c" in s.signs
            else -> "$c" in s.signs || kana.getOrNull(i + 1).let { n -> n != null && n in "ゃゅょャュョ" && "$c$n" in s.signs }
        }
    }

    /**
     * Is every sign of it learnt for good? Only such words come to be learnt. An alphabet that isn't studied is asked of nobody.
     * っ counts with its big つ, ィ — with イ, ー needs no learning, きゃ is a sign of its own.
     */
    fun written(kana: String, s: Save): Boolean {
        fun ok(t: String) = s.signs[t]?.learnt == true || !s.learns(if (t[0] >= 'ァ') Strand.KATAKANA else Strand.HIRAGANA)
        return kana.indices.all { i ->
            val c = kana[i]
            when {
                c == 'ー' -> true
                c == 'っ' -> ok("つ"); c == 'ッ' -> ok("ツ")
                c in "ァィゥェォ" -> ok("${c + 1}")
                c in PAIRED -> i > 0 && ok("${kana[i - 1]}$c")
                kana.getOrNull(i + 1).let { it != null && it in PAIRED } -> true   // the pair answers for it
                else -> ok("$c")
            }
        }
    }
    private const val PAIRED = "ゃゅょャュョ"

    /** A word the sign is met in: one that can be read with what is known — or at least a short one. */
    fun example(x: Sign, s: Save): Word? {
        val with = s.copy(signs = s.signs + (x.text to WordState()))
        val list = Words.n5.filter { x.text in it.kana && it.kana.length > 1 }
        return list.filter { readable(it.kana, with) }.minByOrNull { it.kana.length } ?: list.minByOrNull { it.kana.length }
    }

    private val alike: List<String> by lazy { Data.lines("kana/alike.txt") }
    /** Signs a beginner mixes [x] up with. */
    fun alike(x: Sign): Set<String> {
        val c = if (x.kind != KanaKind.VOICED) x.text else bare(hira(x.text)[0]).let { if (x.alphabet == Alphabet.KATAKANA) kata("$it") else "$it" }
        return alike.filter { c[0] in it }.flatMap { g -> g.map { "$it" } }.toSet() - x.text
    }
    /** The sign without its marks: が → か. */
    private fun bare(c: Char): Char = voiced.firstOrNull { c in it.first }?.let { (r, b) -> b[r.indexOf(c)] } ?: c
}

sealed interface SignCard : Card {
    val sign: Sign
    override val strand: Strand get() = sign.alphabet.strand
    override val key: String get() = sign.text
    /** Meeting: the strokes draw themselves, the hint, [word] — where the sign works. */
    class Meet(override val sign: Sign, val word: Word?) : SignCard { override val look get() = true }
    /** Over the grey model, stroke by stroke. */
    class Trace(override val sign: Sign) : SignCard { override val look get() = true }
    /** Sign → sound, or sound → sign: for the pairs, きゃ, — they aren't written by themselves. */
    class Choice(override val sign: Sign, val toSound: Boolean, val options: List<Sign>) : SignCard
    /** From memory. */
    class Write(override val sign: Sign) : SignCard
}

/** Makes the cards about signs. [seen] — is the sign known, or does it come in this round? */
class SignDealer(private val rnd: Random, private val seen: (Sign) -> Boolean) {
    /** What a sign of this level needs: to be traced — or to be written from memory. A pair isn't written, it is recognised: first by the sign, then by the sound. */
    fun ask(s: Sign, level: Int): SignCard = if (level <= Ladder.SHOWN) { if (s.writable) SignCard.Trace(s) else choice(s, true) } else if (s.writable) SignCard.Write(s) else choice(s, false)

    /** The wrong ones: first those that look alike, then those met already, then the rest. */
    fun choice(s: Sign, toSound: Boolean): SignCard {
        val alike = Kana.alike(s)
        val wrong = Kana.of(s.alphabet).filter { (it.kind == KanaKind.SMALL) == (s.kind == KanaKind.SMALL) && it.sound != s.sound }.shuffled(rnd)
            .sortedBy { (if (it.text in alike) 0 else 2) + (if (seen(it)) 0 else if (it.kind == s.kind) 1 else 3) }
        return SignCard.Choice(s, toSound, (wrong.distinctBy { it.sound }.take(3) + s).shuffled(rnd))
    }
}
