package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.help.Kanji
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.JaWord
import kotlin.random.Random

/** A word a kanji is shown and asked in: every sign has its reading over it. */
class GlyphWord(val ja: JaWord, val ru: String) {
    val text: String get() = ja.text
    val kana: String get() = ja.kana
    val signs: Set<Char> = text.filter { it in '一'..'龯' }.toSet()
    /** One sign and nothing else: 山. It has other readings, too, so it is asked together with the meaning. */
    val bare: Boolean get() = text.length == 1
    override fun toString() = "$text $kana"
}

/** A kanji to learn. [text] is the key of its progress; the readings and the meaning — [info]. */
class Glyph(val info: Kanji, val step: Int, val hint: String, val examples: List<GlyphWord>) {
    val sign: Char get() = info.sign
    val text: String = "${info.sign}"
    val ru: String get() = info.ru
    /** One word for it. */
    val short: String get() = ru.substringBefore(',').substringBefore(';')
    override fun toString() = "$text $ru"
}
/** Kanji learnt side by side. [gate] — the lesson that has to come before them. */
class GlyphStep(val title: String, val gate: String, val list: List<Glyph>)

/** The kanji of N5 as a course: resources/kanji/learn.txt. */
object Glyphs {
    val steps: List<GlyphStep> by lazy { parse(Glyphs::class.java.getResourceAsStream("/kanji/learn.txt")!!.use { it.readBytes().toString(Charsets.UTF_8) }) }
    val all: List<Glyph> by lazy { steps.flatMap { it.list } }
    val byText: Map<String, Glyph> by lazy { all.associateBy { it.text } }
    /** Every example with the sign in it, also those written at other signs. */
    private val bySign: Map<Char, List<GlyphWord>> by lazy { all.associate { g -> g.sign to (g.examples + words.filter { g.sign in it.signs && it !in g.examples }) } }
    val words: List<GlyphWord> by lazy { all.flatMap { it.examples } }

    fun parse(src: String): List<GlyphStep> {
        val info = N5.kanji.associateBy { it.sign }
        val out = ArrayList<GlyphStep>()
        for (block in src.split(Regex("\\n(?=## )"))) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() && (!it.startsWith("#") || it.startsWith("## ")) }
            if (lines.isEmpty()) continue
            val (title, gate) = lines[0].drop(3).split(';')
            val step = out.size
            out += GlyphStep(title, gate, lines.drop(1).map { l ->
                val f = l.split(';')
                require(f.size == 3 && f[0].length == 1) { "Не разобрать строку: $l" }
                Glyph(info[f[0][0]] ?: error("${f[0]}: нет в kanji.csv"), step, f[1], f[2].split(" | ").map { w -> val (ja, ru) = w.split(" = "); GlyphWord(Ja.word(ja), ru) })
            })
        }
        return out
    }

    fun open(g: Glyph, s: Save): Boolean = !s.learns(Strand.IDEAS) || steps[g.step].gate in s.lessons
    /** What is left of the step to learn now. Empty — all are learnt, or a lesson goes first ([waits]). */
    fun nextRow(s: Save): List<Glyph> {
        val first = all.firstOrNull { it.text !in s.kanji } ?: return emptyList()
        if (!open(first, s)) return emptyList()
        val left = steps[first.step].list.filter { it.text !in s.kanji }
        // four are two and two, not three and a lonely one
        return left.take(if (left.size == Balance.NEW_KANJI + 1) Balance.NEW_KANJI - 1 else Balance.NEW_KANJI)
    }
    fun waits(s: Save): String? = all.firstOrNull { it.text !in s.kanji }?.takeIf { !open(it, s) }?.let { steps[it.step].gate }
    fun due(s: Save, now: Long): List<Glyph> = all.filter { (s.kanji[it.text]?.due ?: Long.MAX_VALUE) <= now }
    fun shaky(s: Save): Int = all.count { (s.kanji[it.text]?.level ?: 9) <= 1 }

    /** The words with this sign that can be read when [known] are known: its own first. */
    fun readable(g: Glyph, known: (String) -> Boolean): List<GlyphWord> = bySign.getValue(g.sign).filter { w -> w.signs.all { it == g.sign || known("$it") } }
    /** Are all the kanji of this writing learnt? With no kanji in it there is nothing to show: false. */
    fun known(text: String, s: Save): Boolean = text !in usuallyKana && text.any { it in '一'..'龯' } && text.all { it !in '一'..'龯' || "$it" in s.kanji }
    /** The dictionary has them in kanji, people write them in kana. */
    private val usuallyKana = setOf("今日は", "何れ", "何の", "何時", "何時も", "出来る", "下さい")

    // what beginners mix up: the wrong answers come from here first
    private val alike = listOf(
        "人入八大", "大天本木休", "木本休来水", "日目白百月", "月日目円用", "土上下工", "十千午半", "午年半十", "水木火小少", "火水人大小", "大天小犬", "右左名古石", "口日目四円国", "四西国口円", "手毎年午", "父母友六", "六父八立", "母毎女安",
        "見買耳目", "耳目見聞", "間聞時日", "聞間耳開", "語話読言", "話語読電", "会今食金", "今会食分", "高店駅古", "店高古国", "東車電書", "車東中間", "書東車言", "学字子気空", "空学安気", "安女空学", "先生年土", "生先立土", "男前間父", "前後時男", "花休何安", "週道間後", "道週前食",
        "外名多右", "名外多右", "行後何外", "後行何前", "何休後行", "左右友父", "友左右父", "雨電両円", "電雨車魚", "新話社校", "駅社道読", "魚電買見", "北外出比", "万五九七", "九七万力", "七九十北", "分今八万", "出山入北", "山出川小", "川山三小", "足出口見", "中口車半", "社休校会", "校社休本", "五三万王", "三二五川", "一二三十", "二一三土", "千十午年", "百白日目", "白百日目", "南雨円時", "西四百国", "円月四南", "長書車食", "食飲長金", "飲食読休", "女母子安", "子女学手", "多名外少", "少小多川", "気年来先", "来気年木", "金食会土", "立六土生", "古右左百", "下上土不", "買見魚読", "半平午手", "国四円西", "毎母海年", "時間寺日", "読話語言", "言語話読", "天大人火", "入人八分", "八人入六",
    )
    fun alike(g: Glyph): List<Glyph> = alike.filter { it[0] == g.sign }.flatMap { it.drop(1).toList() }.plus(alike.filter { g.sign in it }.map { it[0] }).distinct().filter { it != g.sign }.mapNotNull { byText["$it"] }
}

sealed interface GlyphCard {
    val glyph: Glyph
    /** Meeting: the strokes draw themselves, the meaning, what it looks like, the words. */
    class Meet(override val glyph: Glyph) : GlyphCard
    /** Over the grey model, stroke by stroke. */
    class Trace(override val glyph: Glyph) : GlyphCard
    /** Sign → meaning, or meaning → sign. */
    class Meaning(override val glyph: Glyph, val toMeaning: Boolean, val options: List<Glyph>) : GlyphCard
    /** How is this word read? The first part of the exam. */
    class Read(override val glyph: Glyph, val word: GlyphWord, val options: List<String>) : GlyphCard
    /** Which sign is this word written with? [options] — what may stand in the sign's place. */
    class Spell(override val glyph: Glyph, val word: GlyphWord, val options: List<Glyph>) : GlyphCard { fun with(g: Glyph) = word.text.replace(glyph.sign, g.sign) }
    /** From memory; [word] — where it is heard. */
    class Write(override val glyph: Glyph, val word: GlyphWord) : GlyphCard
}

/**
 * A round of kanji: a few new ones (met and traced, then recognised, then read in a word, then written from memory) and what is due.
 * The same rules as for the kana and the words: a mistake takes nothing away, the sign comes back at the end.
 */
class GlyphRound(save: Save, now: Long, private val rnd: Random = Random.Default, /** new ones may come, too */ fresh: Boolean = true) {
    private enum class Kind { LOOK, NEW, NEW_LAST, DUE, EARLY, RETRY }
    private class Step(val card: GlyphCard, val kind: Kind)

    private val queue = ArrayDeque<Step>()
    private val states = HashMap(save.kanji)
    private var answered = false
    private val news: List<Glyph>

    val progress: Map<String, WordState> get() = HashMap(states)
    var done = 0; private set
    var earned = 0; private set
    val newGlyphs = ArrayList<Glyph>()
    val card: GlyphCard? get() = queue.firstOrNull()?.card
    val left: Int get() = queue.size

    init {
        val due = Glyphs.due(save, now).sortedBy { states.getValue(it.text).due }.take(Balance.ROUND)
        news = if (!fresh || due.size >= Balance.ROUND || Glyphs.shaky(save) >= Balance.SHAKY_MAX) emptyList() else Glyphs.nextRow(save)
        val early = if (due.isEmpty() && news.isEmpty()) Glyphs.all.filter { it.text in states }.sortedBy { states.getValue(it.text).due }.take(Balance.ROUND) else emptyList()

        for (g in news) { queue += Step(GlyphCard.Meet(g), Kind.LOOK); queue += Step(GlyphCard.Trace(g), Kind.LOOK) }
        for (g in news.shuffled(rnd)) queue += Step(meaning(g, true), Kind.NEW)
        queue += (due.map { Step(ask(it), Kind.DUE) } + early.map { Step(ask(it), Kind.EARLY) }).shuffled(rnd)
        for (g in news.shuffled(rnd)) queue += Step(read(g), Kind.NEW)
        for (g in news.shuffled(rnd)) queue += Step(write(g), Kind.NEW_LAST)
    }

    /** Meet and Trace want no answer. */
    val needsAnswer: Boolean get() = card != null && card !is GlyphCard.Meet && card !is GlyphCard.Trace

    fun answer(right: Boolean, now: Long): Int {
        val step = queue.first()
        check(needsAnswer && !answered)
        answered = true
        val id = step.card.glyph.text
        val old = states[id]
        when (step.kind) {
            Kind.NEW_LAST -> { states[id] = WordState(1, if (right) now + Balance.repeatAfter(1) else now); newGlyphs += step.card.glyph }
            Kind.DUE -> { val level = ((old?.level ?: 1) + if (right) 1 else -1).coerceIn(1, Balance.LEVEL_MAX); states[id] = WordState(level, now + Balance.repeatAfter(if (right) level else 1)) }
            Kind.EARLY -> if (!right && old != null) states[id] = old.copy(due = now)
            Kind.LOOK, Kind.NEW, Kind.RETRY -> {}
        }
        if (!right) {
            val c = step.card
            if (c is GlyphCard.Write) queue += Step(GlyphCard.Trace(c.glyph), Kind.LOOK)
            queue += Step(when (c) { is GlyphCard.Meaning -> meaning(c.glyph, c.toMeaning); is GlyphCard.Read -> read(c.glyph, c.word); is GlyphCard.Spell -> spell(c.glyph, c.word); else -> c }, Kind.RETRY)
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

    private fun known(text: String) = text in states || news.any { it.text == text }
    private fun word(g: Glyph) = Glyphs.readable(g, ::known).random(rnd)

    private fun ask(g: Glyph): GlyphCard = when (rnd.nextInt(if ((states[g.text]?.level ?: 1) <= 1) 6 else 9)) {
        0, 1 -> meaning(g, true)
        2 -> meaning(g, false)
        3, 4, 5 -> read(g)
        6, 7 -> spell(g)
        else -> write(g)
    }
    /** The sign's own sound has to be heard in the word: not 今日, read as a whole. */
    private fun write(g: Glyph): GlyphCard = GlyphCard.Write(g, Glyphs.readable(g, ::known).filter { w -> w.ja.parts.any { it.first == g.text } }.ifEmpty { g.examples }.random(rnd))

    /** Lookalikes first — of those the player has seen; then the neighbours. */
    private fun others(g: Glyph): List<Glyph> { val alike = Glyphs.alike(g); return Glyphs.all.filter { it !== g }.shuffled(rnd).sortedBy { (if (known(it.text)) 0 else if (it.step <= g.step) 2 else 4) + (if (it in alike) 0 else if (it.step == g.step) 1 else 2) } }
    private fun meaning(g: Glyph, toMeaning: Boolean) = GlyphCard.Meaning(g, toMeaning, (others(g).take(3) + g).shuffled(rnd))
    /** Here only the shape matters: lookalikes even if they are not learnt yet. A sign that makes another real word of it with the same reading isn't a mistake, so it doesn't come. */
    private fun spell(g: Glyph, w: GlyphWord = word(g)): GlyphCard {
        val alike = Glyphs.alike(g).shuffled(rnd)
        val wrong = (alike + others(g)).distinct().filter { o -> o.sign !in w.signs && Glyphs.words.none { it.text == w.text.replace(g.sign, o.sign) } }
        return GlyphCard.Spell(g, w, (wrong.take(3) + g).shuffled(rnd))
    }
    private fun read(g: Glyph, w: GlyphWord = word(g)) = GlyphCard.Read(g, w, (Readings.wrong(g, w, rnd).take(3) + w.kana).shuffled(rnd))
}

/** Wrong readings that look right: the sign's other reading, a sound too long or too short, the reading of another sign. */
object Readings {
    private const val VOICELESS = "かきくけこさしすせそたちつてとはひふへほ"
    private const val VOICED = "がぎぐげござじずぜぞだぢづでどばびぶべぼ"
    private const val P = "はひふへほ"
    private const val PA = "ぱぴぷぺぽ"

    fun hira(s: String) = s.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
    private fun on(k: Kanji) = k.on.map(::hira)
    private fun kun(k: Kanji) = k.kun.map { it.substringBefore('.') }

    /** All the readings this writing has in the game: none of them may be called wrong. */
    private val right: Map<String, Set<String>> by lazy { (Glyphs.words.map { it.text to it.kana } + Words.all.map { it.kanji to it.kana }).groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() } }

    fun wrong(g: Glyph, w: GlyphWord, rnd: Random): List<String> {
        val part = w.ja.parts.indexOfFirst { g.sign in it.first }
        val (signs, slot) = w.ja.parts[part].let { it.first to it.second!! }
        // read as a whole: 今日. Its parts have readings that are right in other places, so only other words of this kind go
        if (signs.length > 1) return clean(Glyphs.words.filter { x -> x.ja.parts.any { it.first.length > 1 && it.second != null } }.map { it.kana }.shuffled(rnd) + Glyphs.words.map { it.kana }.filter { abs(it, w.kana) <= 1 }.shuffled(rnd), w)
        fun put(x: String) = w.ja.parts.withIndex().joinToString("") { (i, p) -> if (i == part) x else p.second ?: p.first }
        val tail = w.ja.parts.getOrNull(part + 1)?.takeIf { it.second == null }?.first
        val own = when {
            // 山 alone: «сан» is wrong; another Japanese reading might be right, too
            w.bare -> if (slot in kun(g.info)) on(g.info) else emptyList()
            else -> on(g.info) + kun(g.info)
        }.filter { it.isNotEmpty() && it != slot && base(it) != base(slot) }.map(::put).shuffled(rnd)
        // a Japanese word of its own hardly begins with «г» or «п» by mistake: there only the length is played with
        val near = near(slot, voice = part > 0 || slot in on(g.info)).filter { part > 0 || it[0] !in PA }.map(::put).shuffled(rnd)
        // 飲む among よむ and やすむ: real words with the same tail are the best company
        val same = if (tail != null && part == 0) Glyphs.words.filter { it.ja.parts.size == w.ja.parts.size && it.ja.parts[0].second != null && it.ja.parts[1] == w.ja.parts[1] }.map { it.kana }.shuffled(rnd) else emptyList()
        val kind = if (w.bare) Glyphs.words.filter { it.bare }.map { it.kana } else if (slot in on(g.info)) Glyphs.all.flatMap { on(it.info) } else Glyphs.all.flatMap { kun(it.info) }
        val foreign = kind.filter { it.isNotEmpty() && abs(it, slot) <= 1 }.distinct().shuffled(rnd).sortedBy { abs(it, slot) }.map(::put)
        val mixed = own.take(if (same.size > 1) 1 else 2) + same.take(2) + (if (tail == null) near.take(1) else emptyList()) + foreign.take(4) + near + own
        // 学校, 八百: after っ little can stand, so the other half is changed, too
        val rest = w.ja.parts.indices.filter { it != part && w.ja.parts[it].second != null }.flatMap { i ->
            val (k, r) = w.ja.parts[i]; val info = Glyphs.byText[k]?.info
            fun swap(x: String) = w.ja.parts.withIndex().joinToString("") { (j, p) -> if (j == i) x else p.second ?: p.first }
            (if (info == null) emptyList() else on(info) + kun(info)).filter { it.isNotEmpty() && it != r }.map(::swap) + near(r!!, voice = i > 0).map(::swap)
        }.shuffled(rnd)
        return clean(mixed + rest, w).let { l -> if (l.size >= 3) l else (l + clean(Glyphs.words.map { it.kana }.filter { abs(it, w.kana) == 0 }.shuffled(rnd), w)).distinct() }
    }

    private fun clean(l: List<String>, w: GlyphWord) = l.distinct().filter { it != w.kana && it !in right[w.text].orEmpty() && sayable(it) }
    /** っ stands only before the sounds it can double. */
    private fun sayable(s: String) = s.indices.none { s[it] == 'っ' && s.getOrNull(it + 1).let { n -> n == null || n !in "かきくけこさしすせそたちつてとぱぴぷぺぽ" } }
    private fun abs(a: String, b: String) = kotlin.math.abs(a.length - b.length)
    private fun base(s: String): String = s.mapIndexed { i, c -> if (i == 0) VOICED.indexOf(c).let { if (it >= 0) VOICELESS[it] else PA.indexOf(c).let { p -> if (p >= 0) P[p] else c } } else if (c == 'っ') 'つ' else c }.joinToString("")

    /** Longer, shorter, voiced or not. */
    fun near(slot: String, voice: Boolean = true): List<String> = buildList {
        val c = slot[0]
        if (slot.length > 2 && slot.last() == 'う' || slot.length > 2 && slot.last() == 'っ') add(slot.dropLast(1))
        if (slot.last() in "こそとのほもよろごぞどぼょゅ") add(slot + 'う')
        if (!voice) return@buildList
        VOICELESS.indexOf(c).let { if (it >= 0) add(VOICED[it] + slot.drop(1)) }
        VOICED.indexOf(c).let { if (it >= 0) add(VOICELESS[it] + slot.drop(1)) }
        P.indexOf(c).let { if (it >= 0) add(PA[it] + slot.drop(1)) }
        PA.indexOf(c).let { if (it >= 0) add(P[it] + slot.drop(1)) }
    }.filter { it.isNotEmpty() && it[0] != 'ぢ' && it[0] != 'づ' }
}
