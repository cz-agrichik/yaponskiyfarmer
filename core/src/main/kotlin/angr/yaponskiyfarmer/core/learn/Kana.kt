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

    /** What a sign is built on: the same sound in hiragana, the sign without its marks, both halves of a pair. There is no other order among them (Ways). */
    fun before(x: Sign): List<Sign> = buildList {
        if (x.alphabet == Alphabet.KATAKANA) add(byText.getValue(hira(x.text)))
        when (x.kind) {
            KanaKind.PLAIN -> {}
            KanaKind.VOICED -> add(byText.getValue(bare(hira(x.text)[0]).let { if (x.alphabet == Alphabet.KATAKANA) kata("$it") else "$it" }))
            KanaKind.SMALL -> { add(byText.getValue(x.text.take(1))); add(byText.getValue("${x.text[1] + 1}")) }
        }
    }

    /** The alphabet to open: the one in play now. */
    fun current(s: Save): Alphabet = if (Alphabet.entries.all { it == Alphabet.HIRAGANA || of(it).none { x -> x.text in s.signs } } || of(Alphabet.HIRAGANA).any { s.signs[it.text]?.learnt == false }) Alphabet.HIRAGANA else Alphabet.KATAKANA

    /** Can the player read this kana already? っ counts with its big つ, ー needs no learning, きゃ is a sign of its own. */
    fun readable(kana: String, s: Save): Boolean = kana.isNotEmpty() && kana.indices.all { i ->
        when (val c = kana[i]) {
            'ー' -> true
            'っ' -> "つ" in s.signs; 'ッ' -> "ツ" in s.signs
            'ゃ', 'ゅ', 'ょ', 'ャ', 'ュ', 'ョ' -> i > 0 && "${kana[i - 1]}$c" in s.signs
            else -> "$c" in s.signs || kana.getOrNull(i + 1).let { n -> n != null && n in "ゃゅょャュョ" && "$c$n" in s.signs }
        }
    }

    /** The signs a writing is made of. っ counts with its big つ, ィ — with イ, ー needs no learning, きゃ is a sign of its own. */
    fun signs(kana: String): List<Sign> = kana.indices.mapNotNull { i ->
        val c = kana[i]
        when {
            c == 'ー' || c == '*' -> null
            c == 'っ' -> "つ"; c == 'ッ' -> "ツ"
            c in "ァィゥェォ" -> "${c + 1}"
            c in PAIRED -> "${kana[i - 1]}$c"
            kana.getOrNull(i + 1).let { it != null && it in PAIRED } -> null   // the pair answers for it
            else -> "$c"
        }?.let { byText.getValue(it) }
    }.distinct()
    /** Is every sign of it learnt for good? Only such words come to be learnt. An alphabet that isn't studied is asked of nobody. */
    fun written(kana: String, s: Save): Boolean = signs(kana).all { it.item.settled(s) }
    private const val PAIRED = "ゃゅょャュョ"

    /** A word the sign is met in: one that can be read with what is known — or at least a short one. Nothing in it is still to be explained, if it can be helped. */
    fun example(x: Sign, s: Save): Word? {
        val with = s.copy(signs = s.signs + (x.text to WordState()))
        val list = Words.n5.filter { x.text in it.kana && it.kana.length > 1 }
        return list.sortedBy { it.kana.length }.let { l -> l.firstOrNull { readable(it.kana, with) && Gates.shut(it, s) == null } ?: l.firstOrNull { Gates.shut(it, s) == null } ?: l.firstOrNull() }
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
