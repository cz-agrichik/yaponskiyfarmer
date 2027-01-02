package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.help.Kanji
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.JaWord
import angr.yaponskiyfarmer.core.school.Lessons
import kotlin.random.Random

/** A word a kanji is shown and asked in: every sign has its reading over it. */
class GlyphWord(val ja: JaWord, val ru: String) {
    val text: String get() = ja.text
    val kana: String get() = ja.kana
    val signs: Set<Char> = text.filter { it in '一'..'龯' }.toSet()
    /** One sign and nothing else: 山. It has other readings, too, so it is asked together with the meaning. */
    val bare: Boolean get() = text.length == 1
    /** Every sign in it is read in Japanese: 山, 食べる, — not 火山. The other reading has to be explained first (Glyphs.both). */
    val japanese: Boolean by lazy { ja.parts.all { (t, ruby) -> ruby == null || (t.length == 1 && N5.kanji.firstOrNull { it.sign == t[0] }?.kun?.any { it.substringBefore('.') == ruby } == true) } }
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
/** Kanji about one thing. What goes first among them isn't written down (Ways); a lesson may open them all at once. */
class GlyphStep(val title: String, val list: List<Glyph>)

/** The kanji of N5: resources/kanji/learn.txt. */
object Glyphs {
    val steps: List<GlyphStep> by lazy { parse(Data.text("kanji/learn.txt")) }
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
            val title = lines[0].drop(3).trim()
            val step = out.size
            out += GlyphStep(title, lines.drop(1).map { l ->
                val f = l.split(';')
                require(f.size == 3 && f[0].length == 1) { "Не разобрать строку: $l" }
                Glyph(info[f[0][0]] ?: error("${f[0]}: нет в kanji.csv"), step, f[1], f[2].split(" | ").map { w -> val (ja, ru) = w.split(" = "); GlyphWord(Ja.word(ja), ru) })
            })
        }
        return out
    }

    /** A sign comes after its own word: 山 — when «яма» is learnt. If there is no such word in the decks — when it can be read by letters; and after the other signs of that word. */
    fun before(g: Glyph): List<Need> = g.examples[0].let { w ->
        (Words.look("${w.text}:${w.kana}")?.let { listOf(it.item) } ?: Kana.signs(w.kana).map { it.item }) + w.signs.filter { it != g.sign }.mapNotNull { byText["$it"]?.item }
    }.map { Need.One(it) }

    /** The words with this sign that can be read when [known] are known: its own first. [both] — the Chinese readings are no news any more. */
    fun readable(g: Glyph, both: Boolean = true, known: (String) -> Boolean): List<GlyphWord> = bySign.getValue(g.sign).filter { w -> (both || w.japanese) && w.signs.all { it == g.sign || known("$it") } }
    /** Has it been explained why one sign is read in two ways? */
    fun both(s: Save): Boolean = Lessons.explained("два чтени", s)
    /** Its own words, as far as they can be shown now. */
    fun examples(g: Glyph, s: Save): List<GlyphWord> = if (both(s)) g.examples else g.examples.filter { it.japanese }.ifEmpty { g.examples.take(1) }
    /** Are all the kanji of this writing learnt? With no kanji in it there is nothing to show: false. */
    fun known(text: String, s: Save): Boolean = text !in usuallyKana && text.any { it in '一'..'龯' } && text.all { it !in '一'..'龯' || "$it" in s.kanji }
    /** The kanji of a word in a sentence, if the player has written all of them over the model at least: then it stands without the reading, and to understand the sentence is to read them. */
    fun unaided(w: JaWord, s: Save): List<String> = w.parts.filter { it.second != null }.flatMap { (t, _) -> t.map { "$it" } }.let { l -> if (l.all { (s.kanji[it]?.level ?: 0) >= Ladder.TRACED }) l else emptyList() }
    /** The dictionary has them in kanji, people write them in kana. */
    private val usuallyKana: Set<String> by lazy { Data.lines("words/kana.txt").toSet() }

    /** What beginners mix up, kanji/alike.txt: the wrong answers come from here first. */
    private val alike: List<String> by lazy { Data.lines("kanji/alike.txt").map { it.replace(" ", "") } }
    fun alike(g: Glyph): List<Glyph> = alike.filter { it[0] == g.sign }.flatMap { it.drop(1).toList() }.plus(alike.filter { g.sign in it }.map { it[0] }).distinct().filter { it != g.sign }.mapNotNull { byText["$it"] }
}

sealed interface GlyphCard : Card {
    val glyph: Glyph
    override val strand: Strand get() = Strand.KANJI
    override val key: String get() = glyph.text
    /** Meeting: the strokes draw themselves, the meaning, what it looks like, the words. */
    class Meet(override val glyph: Glyph) : GlyphCard { override val look get() = true }
    /** Over the grey model, stroke by stroke. */
    class Trace(override val glyph: Glyph) : GlyphCard { override val look get() = true }
    /** Sign → meaning, or meaning → sign. */
    class Meaning(override val glyph: Glyph, val toMeaning: Boolean, val options: List<Glyph>) : GlyphCard
    /** How is this word read? The first part of the exam. */
    class Read(override val glyph: Glyph, val word: GlyphWord, val options: List<String>) : GlyphCard
    /** Which sign is this word written with? [options] — what may stand in the sign's place. */
    class Spell(override val glyph: Glyph, val word: GlyphWord, val options: List<Glyph>) : GlyphCard { fun with(g: Glyph) = word.text.replace(glyph.sign, g.sign) }
    /** From memory; [word] — where it is heard. */
    class Write(override val glyph: Glyph, val word: GlyphWord) : GlyphCard
}

/** Makes the cards about kanji. [known] — is the sign known, or does it come in this round? Only such stand in the words. */
class GlyphDealer(private val rnd: Random, private val both: Boolean = true, private val known: (String) -> Boolean) {
    private fun word(g: Glyph) = Glyphs.readable(g, both, known).ifEmpty { g.examples.take(1) }.random(rnd)

    /** A question without the pen: the meaning, the reading, the spelling. */
    fun quiz(g: Glyph): GlyphCard = when (if (Glyphs.readable(g, both, known).isEmpty()) 0 else rnd.nextInt(8)) {   // 天 has no word to be read in until 気 is met
        0, 1 -> meaning(g, true)
        2 -> meaning(g, false)
        3, 4, 5 -> read(g)
        else -> spell(g)
    }
    /** The sign's own sound has to be heard in the word: not 今日, read as a whole. */
    fun write(g: Glyph): GlyphCard = GlyphCard.Write(g, Glyphs.readable(g, both, known).filter { w -> w.ja.parts.any { it.first == g.text } }.ifEmpty { g.examples }.random(rnd))

    /** Lookalikes first — of those the player has seen; then the neighbours. */
    private fun others(g: Glyph): List<Glyph> { val alike = Glyphs.alike(g); return Glyphs.all.filter { it !== g }.shuffled(rnd).sortedBy { (if (known(it.text)) 0 else if (it.step <= g.step) 2 else 4) + (if (it in alike) 0 else if (it.step == g.step) 1 else 2) } }
    fun meaning(g: Glyph, toMeaning: Boolean) = GlyphCard.Meaning(g, toMeaning, (others(g).take(3) + g).shuffled(rnd))
    /** Here only the shape matters: lookalikes even if they are not learnt yet. A sign that makes another real word of it with the same reading isn't a mistake, so it doesn't come. */
    fun spell(g: Glyph, w: GlyphWord = word(g)): GlyphCard {
        val alike = Glyphs.alike(g).shuffled(rnd)
        val wrong = (alike + others(g)).distinct().filter { o -> o.sign !in w.signs && Glyphs.words.none { it.text == w.text.replace(g.sign, o.sign) } }
        return GlyphCard.Spell(g, w, (wrong.take(3) + g).shuffled(rnd))
    }
    fun read(g: Glyph, w: GlyphWord = word(g)) = GlyphCard.Read(g, w, (Readings.wrong(g, w, rnd).take(3) + w.kana).shuffled(rnd))
}

/** Wrong readings that look right: the sign's other reading, a sound too long or too short, the reading of another sign. */
object Readings {
    // the voiced rows; はひふへほ has two of them, ば and ぱ
    private val first = Kana.voiced.distinctBy { it.second }
    private val VOICELESS = first.joinToString("") { it.second }
    private val VOICED = first.joinToString("") { it.first }
    private val P = (Kana.voiced - first.toSet()).joinToString("") { it.second }
    private val PA = (Kana.voiced - first.toSet()).joinToString("") { it.first }

    private fun on(k: Kanji) = k.on.map(Kana::hira)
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
