package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.write.Shapes
import kotlin.random.Random

enum class Alphabet { HIRAGANA, KATAKANA }
/** Plain signs, signs with the voicing marks, pairs with a small や ゆ よ. */
enum class KanaKind { PLAIN, VOICED, SMALL }

/** One sign to learn: か, が or きゃ. [text] is the key of its progress. [ask] — the sound as a task: some signs sound the same. */
class Sign(val text: String, val alphabet: Alphabet, val kind: KanaKind, val row: Int, val hint: String?) {
    val sound: String = Kiriji.of(text)
    val ask: String = when (text) {
        "を", "ヲ" -> "о (частица)"
        "ぢ", "ヂ" -> "дзи (от «ти»)"
        "づ", "ヅ" -> "дзу (от «цу»)"
        else -> sound
    }
    /** Pairs are only read: their parts are written already. */
    val writable: Boolean get() = text.length == 1 && Shapes.of(text[0]) != null
    override fun toString() = "$text $sound"
}

object Kana {
    private val rows = listOf("あいうえお", "かきくけこ", "さしすせそ", "たちつてと", "なにぬねの", "はひふへほ", "まみむめも", "やゆよ", "らりるれろ", "わをん")
    private val voiced = listOf("がぎぐげご", "ざじずぜぞ", "だぢづでど", "ばびぶべぼ", "ぱぴぷぺぽ")
    private val small = listOf("き", "し", "ち", "に", "ひ", "み", "り", "ぎ", "じ", "び", "ぴ")

    private val hints: Map<Char, String> by lazy {
        Kana::class.java.getResourceAsStream("/kana/hints.txt")!!.use { it.readBytes().toString(Charsets.UTF_8) }.lines().filter { it.isNotBlank() && !it.startsWith("#") }.associate { it[0] to it.drop(2).trim() }
    }

    val all: List<Sign> by lazy {
        Alphabet.entries.flatMap { a ->
            fun t(s: String) = if (a == Alphabet.HIRAGANA) s else s.map { it + 0x60 }.joinToString("")
            var row = 0
            rows.flatMap { r -> row++; r.map { c -> t("$c").let { Sign(it, a, KanaKind.PLAIN, row, hints[it[0]]) } } } +
                voiced.flatMap { r -> row++; r.map { Sign(t("$it"), a, KanaKind.VOICED, row, null) } } +
                small.flatMap { c -> row++; "ゃゅょ".map { Sign(t("$c$it"), a, KanaKind.SMALL, row, null) } }
        }
    }
    val byText: Map<String, Sign> by lazy { all.associateBy { it.text } }
    fun of(a: Alphabet) = all.filter { it.alphabet == a }
    fun plain(a: Alphabet) = all.filter { it.alphabet == a && it.kind == KanaKind.PLAIN }

    /** The next row to learn: what is left of it. Empty — the alphabet is over, or a lesson goes first ([waits]). */
    fun nextRow(a: Alphabet, s: Save): List<Sign> {
        val first = of(a).firstOrNull { it.text !in s.signs } ?: return emptyList()
        if (!Course.open(first, s)) return emptyList()
        return of(a).filter { it.row == first.row && it.text !in s.signs }
    }
    fun due(a: Alphabet, s: Save, now: Long) = of(a).filter { (s.signs[it.text]?.due ?: Long.MAX_VALUE) <= now }
    /** The lesson the next row waits for: its id. */
    fun waits(a: Alphabet, s: Save): String? = of(a).firstOrNull { it.text !in s.signs }?.takeIf { !Course.open(it, s) }?.let { Course.gate(it.alphabet, it.kind) }
    fun any(a: Alphabet, s: Save) = of(a).any { it.text in s.signs }
    fun shaky(a: Alphabet, s: Save) = of(a).count { (s.signs[it.text]?.level ?: 9) <= 1 }
    /** The alphabet to go on with: hiragana, then katakana; one that waits for a lesson gives way to the other. */
    fun current(s: Save) = Alphabet.entries.firstOrNull { nextRow(it, s).isNotEmpty() } ?: Alphabet.entries.firstOrNull { a -> of(a).any { it.text !in s.signs } } ?: Alphabet.HIRAGANA

    /** Can the player read this kana already? っ, ー and small ゃ ゅ ょ count with their neighbours. */
    fun readable(kana: String, s: Save): Boolean = kana.isNotEmpty() && kana.all { c ->
        when (c) {
            'ー' -> true
            'っ' -> "つ" in s.signs; 'ッ' -> "ツ" in s.signs
            'ゃ' -> "や" in s.signs; 'ゅ' -> "ゆ" in s.signs; 'ょ' -> "よ" in s.signs
            'ャ' -> "ヤ" in s.signs; 'ュ' -> "ユ" in s.signs; 'ョ' -> "ヨ" in s.signs
            else -> "$c" in s.signs
        }
    }

    private val alike = listOf("ぬめねれわあお", "るろら", "さきちまも", "はほまけに", "いりこ", "しつくへてし", "たなに", "うらちえ", "よまほは", "ゆやわ", "すむみお", "そてとろ", "かやせ", "ふひえ", "んえそ", "のめあ")
    private val alikeKata = listOf("シツソンノ", "クケタワフヲウ", "コユロヨエニ", "アマムヤ", "ナメチテオ", "ルレノリ", "スヌマフ", "セヤヒモ", "キサモ", "ホオネ", "ラヲフ", "トイナ", "ミシニ", "ハヘソ", "カクケ", "リソハ")
    /** Signs a beginner mixes [x] up with. */
    internal fun alike(x: Sign): Set<String> {
        fun bare(c: Char) = if (x.kind == KanaKind.VOICED) voicedBase[if (x.alphabet == Alphabet.KATAKANA) c - 0x60 else c]?.let { if (x.alphabet == Alphabet.KATAKANA) it + 0x60 else it } ?: c else c
        val c = bare(x.text[0])
        return (alike + alikeKata).filter { c in it }.flatMap { g -> g.map { "$it" } }.toSet() - x.text
    }
    private val voicedBase: Map<Char, Char> = ("がぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽ" zip "かきくけこさしすせそたちつてとはひふへほはひふへほ").toMap()
}

sealed interface SignCard {
    val sign: Sign
    /** Meeting: the strokes draw themselves, the hint. */
    class Meet(override val sign: Sign) : SignCard
    /** Over the grey model, stroke by stroke. */
    class Trace(override val sign: Sign) : SignCard
    /** Sign → sound, or sound → sign. */
    class Choice(override val sign: Sign, val toSound: Boolean, val options: List<Sign>) : SignCard
    /** From memory. */
    class Write(override val sign: Sign) : SignCard
}

/**
 * A round of the alphabet: a new row (met and traced in twos and threes, then read, then written from memory) and what is due.
 * The same rules as for words: a mistake takes nothing away, the sign comes back at the end — after another look at the model.
 */
class KanaRound(alphabet: Alphabet, save: Save, now: Long, private val rnd: Random = Random.Default, /** a new row may come, too */ fresh: Boolean = true) {
    private enum class Kind { LOOK, NEW, NEW_LAST, DUE, EARLY, RETRY }
    private class Step(val card: SignCard, val kind: Kind)

    private val queue = ArrayDeque<Step>()
    private val states = HashMap(save.signs)
    private var answered = false
    private val pool = Kana.of(alphabet)

    val progress: Map<String, WordState> get() = HashMap(states)
    var done = 0; private set
    var earned = 0; private set
    val newSigns = ArrayList<Sign>()
    val card: SignCard? get() = queue.firstOrNull()?.card
    val left: Int get() = queue.size

    init {
        val lesson = Tutorial.step(save) == Tutorial.Step.KANA
        val due = Kana.due(alphabet, save, now).sortedBy { states.getValue(it.text).due }.take(Balance.ROUND)
        val news = if (!fresh || due.size >= Balance.ROUND || Kana.shaky(alphabet, save) >= Balance.SHAKY_MAX) emptyList() else Kana.nextRow(alphabet, save).take(if (lesson) Tutorial.FIRST_SIGNS else 5)
        val early = if (due.isEmpty() && news.isEmpty()) pool.filter { it.text in states }.sortedBy { states.getValue(it.text).due }.take(Balance.ROUND) else emptyList()

        for (part in news.chunked(if (news.size == 4) 2 else 3)) {
            for (s in part) { queue += Step(SignCard.Meet(s), Kind.LOOK); if (s.writable) queue += Step(SignCard.Trace(s), Kind.LOOK) }
            for (s in part.shuffled(rnd)) queue += Step(choice(s, true), Kind.NEW)
        }
        queue += (due.map { Step(ask(it), Kind.DUE) } + early.map { Step(ask(it), Kind.EARLY) }).shuffled(rnd)
        for (s in news.shuffled(rnd)) queue += Step(if (s.writable) SignCard.Write(s) else choice(s, false), Kind.NEW_LAST)
    }

    /** Meet and Trace want no answer. */
    val needsAnswer: Boolean get() = card is SignCard.Choice || card is SignCard.Write

    fun answer(right: Boolean, now: Long): Int {
        val step = queue.first()
        check(needsAnswer && !answered)
        answered = true
        val id = step.card.sign.text
        val old = states[id]
        when (step.kind) {
            Kind.NEW_LAST -> { states[id] = WordState(1, if (right) now + Balance.repeatAfter(1) else now); newSigns += step.card.sign }
            Kind.DUE -> { val level = ((old?.level ?: 1) + if (right) 1 else -1).coerceIn(1, Balance.LEVEL_MAX); states[id] = WordState(level, now + Balance.repeatAfter(if (right) level else 1)) }
            Kind.EARLY -> if (!right && old != null) states[id] = old.copy(due = now)
            Kind.LOOK, Kind.NEW, Kind.RETRY -> {}
        }
        if (!right) {
            val c = step.card
            if (c is SignCard.Write) queue += Step(SignCard.Trace(c.sign), Kind.LOOK)
            queue += Step(if (c is SignCard.Choice) choice(c.sign, c.toSound) else SignCard.Write(c.sign), Kind.RETRY)
            return 0
        }
        val gain = if (step.kind == Kind.DUE) Balance.KOTO_DUE else Balance.KOTO_ANSWER
        earned += gain
        return gain
    }

    fun next(): Boolean {
        check(answered || !needsAnswer)
        queue.removeFirst()
        done++
        answered = false
        return queue.isNotEmpty()
    }

    private fun ask(s: Sign): SignCard = when {
        s.writable && rnd.nextInt(5) < 2 -> SignCard.Write(s)
        else -> choice(s, rnd.nextBoolean())
    }

    /** The wrong ones: first those that look alike, then those met already, then the rest of the kind. */
    private fun choice(s: Sign, toSound: Boolean): SignCard {
        val alike = Kana.alike(s)
        val wrong = pool.filter { it.kind == s.kind && it.sound != s.sound }.shuffled(rnd).sortedBy { (if (it.text in alike) 0 else 2) + (if (it.text in states || it.row == s.row) 0 else 1) }
        return SignCard.Choice(s, toSound, (wrong.distinctBy { it.sound }.take(3) + s).shuffled(rnd))
    }
}
