package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.write.Shapes
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Plays a round to the end and looks at every card on the way: is it asked fairly? Returns the number of answers. */
fun play(r: Round, now: Long, each: (Card) -> Unit = {}, right: (Card) -> Boolean = { true }): Int {
    var n = 0; var guard = 0
    while (r.card != null) {
        val c = r.card!!
        when (c) {
            is WordCard.Choice -> { assertEquals(4, c.options.map { it.ru }.toSet().size); assertTrue(c.word in c.options) }
            is WordCard.Build -> { assertEquals(Balance.tiles(c.word.letters.size), c.tiles.size); assertTrue(c.tiles.containsAll(c.word.letters)); assertEquals(c.word.kana, c.word.letters.joinToString("")) }
            is SignCard.Choice -> { assertEquals("${c.options}", 4, c.options.map { it.sound }.toSet().size); assertTrue(c.sign in c.options) }
            is GlyphCard.Meaning -> { assertEquals(4, c.options.map { it.ru }.toSet().size); assertTrue(c.glyph in c.options) }
            is GlyphCard.Read -> { assertEquals("${c.word} ${c.options}", 4, c.options.toSet().size); assertTrue(c.word.kana in c.options) }
            is GlyphCard.Spell -> { assertEquals(4, c.options.map { c.with(it) }.toSet().size); assertTrue(c.glyph in c.options) }
            is PhraseCard.Meaning -> { assertEquals(4, c.options.map { it.ru }.toSet().size); assertTrue(c.phrase in c.options) }
            is PhraseCard.Build -> { assertEquals(c.phrase.tiles.size + 2, c.tiles.size); assertEquals(c.tiles.size, c.tiles.map { it.text }.let { l -> l.size }); assertTrue(c.phrase.same(c.phrase.tiles)) }
            else -> assertTrue("$c wants an answer?", c.look || c is SignCard.Write || c is GlyphCard.Write)
        }
        each(c)
        // a wrong answer to a sentence is one of those offered: it says what was not known, a word or the pattern
        if (r.needsAnswer) { val ok = right(c); r.answer(ok, now, missed = if (!ok && c is PhraseCard.Meaning) c.phrase.missed(c.options.filter { it !== c.phrase }.random(Random(n))) else emptyList()); n++ }
        r.next(now); assertTrue("the round must end", guard++ < 200)
    }
    return n
}

class RoundTest {
    private val all = Lessons.byId.keys

    /** Ten cards, whatever they are; the player may want another number. */
    @Test fun tenCards() {
        val s = Save(met = true, lessons = all, tutorial = Tutorial.OVER)
        assertEquals(10, s.cards)
        for (n in Balance.CARDS_CHOICE) for (seed in 0..20) { var k = 0; play(Round(s.copy(cards = n), Strand.entries, Random(seed)), 0, { k++ }); assertEquals("showing something new counts, too", n, k) }
        assertEquals("the choice stays with the new farm", 20, s.copy(cards = 20).newGame().cards)
    }

    /** The first round of all: a sign is shown and traced at once, then written — already in the same round. */
    @Test fun firstSigns() {
        val s = Save(lessons = all); val seen = ArrayList<Card>()
        val r = Round(s, listOf(Strand.HIRAGANA), Random(1)); play(r, 5, { seen += it })
        assertTrue(seen[0] is SignCard.Meet && seen[1] is SignCard.Trace); assertTrue(seen.any { it is SignCard.Write })
        for ((i, c) in seen.withIndex()) if (c is SignCard.Meet) assertTrue("traced at once", (seen[i + 1] as SignCard.Trace).sign === c.sign)
        assertEquals("shown once", r.newSigns.size, seen.count { it is SignCard.Meet }); assertTrue(r.newSigns.size in 2..5)
        // left right after it was shown: next time it is traced, not shown again
        val half = Round(s, listOf(Strand.HIRAGANA), Random(1)); half.next(0); val h = half.into(s)
        assertEquals(1, h.signs.values.single().level); val again = ArrayList<Card>(); play(Round(h, listOf(Strand.HIRAGANA), Random(2)), 1, { again += it })
        val x = h.signs.keys.single(); assertEquals(x, again.first { it is SignCard.Trace }.key); assertTrue(again.none { it is SignCard.Meet && it.key == x })
    }

    /** The player's own table. */
    @Test fun ladder() {
        class End(val level: Int, val petals: Int, val then: Card?)
        fun write(sign: String, level: Int, right: Boolean, slips: Int): End {
            val kanji = sign[0] in '一'..'龯'; val old = mapOf(sign to WordState(level))
            val s = Save(lessons = all, signs = if (kanji) emptyMap() else old, kanji = if (kanji) old else emptyMap())
            for (seed in 0..200) {
                val r = Round(s, listOf(if (kanji) Strand.KANJI else Kana.byText.getValue(sign).alphabet.strand), Random(seed))
                while (r.card != null && r.card!!.key != sign) { if (r.needsAnswer) r.answer(true, 0); r.next(0) }
                if (r.card is GlyphCard && r.card !is GlyphCard.Write) continue   // asked by the head first
                val c = r.card ?: continue; assertTrue("$c", c is SignCard.Write || c is GlyphCard.Write)
                val gain = r.answer(right, 7, slips); val to = r.into(s).let { (if (kanji) it.kanji else it.signs).getValue(sign).level }; r.next(7)
                return End(to, gain, r.card)
            }
            error("$sign isn't asked")
        }
        fun strokes(x: Char) = Shapes.of(x)!!.strokes.size
        assertEquals(listOf(2, 2, 3, 3, 3), listOf('し', 'い', 'ま', 'き', '語').map { Balance.lives(strokes(it)) }); assertEquals(listOf(100, 60, 40), (0..2).map(Balance::prize))
        for (x in listOf("し", "い", "ま", "き")) {
            write(x, 2, true, 0).let { assertEquals("at once", 4, it.level); assertEquals(10, it.petals) }
            write(x, 2, true, 1).let { assertEquals("with a slip", 3, it.level); assertEquals(6, it.petals) }
            write(x, 2, false, Balance.lives(strokes(x[0]))).let { assertEquals("down to 1", 1, it.level); assertEquals(0, it.petals); assertTrue("and traced at once", it.then is SignCard.Trace && it.then.key == x) }
            assertEquals("a chance for 4", 4, write(x, 3, true, 0).level); assertEquals(3, write(x, 3, true, 1).level); assertEquals("or down to 2", 2, write(x, 3, false, 3).level)
        }
        write("ま", 2, true, 2).let { assertEquals(3, it.level); assertEquals("on the last life", 4, it.petals) }
        write("ホ", 2, true, 0).let { assertEquals(4, it.level) }
        // kanji: the same way
        var k = 0
        for (seed in 0..40) { val s = Save(lessons = all, kanji = mapOf("山" to WordState(2))); val r = Round(s, listOf(Strand.KANJI), Random(seed)); val cards = ArrayList<Card>(); play(r, 0, { if (it.key == "山") cards += it })
            if (cards.size >= 2) { k++; assertTrue("asked by the head, then by the hand", cards[0] !is GlyphCard.Write && cards[1] is GlyphCard.Write); assertEquals(4, r.into(s).kanji.getValue("山").level); assertEquals("learnt — doesn't come any more", 2, cards.size) } }
        assertTrue("$k", k > 20)
    }

    /** Until the fourth level a thing is in play, only so many at once; what is learnt never comes again, a new one takes its place. */
    @Test fun inPlay() {
        val rnd = Random(5); var s = Save(met = true, lessons = all, tutorial = Tutorial.OVER); var most = 0
        for (n in 0 until 120) {
            val learnt = (s.signs + s.words + s.kanji + s.patterns).filter { it.value.level >= 4 }.keys
            val r = Round(s, Strand.entries, rnd); var last: Card? = null
            play(r, n.toLong(), { c -> if (c is PhraseCard) r.into(s).let { x -> assertTrue("$c: all in it is learnt already", x.patterns[c.key]?.learnt != true || c.phrase.words.any { x.words[it.id]?.learnt == false }) } else assertFalse("${c.key} is learnt already", c.key in learnt && states(r.into(s), c)!!.learnt); if (last != null && !last!!.look && !c.look) assertNotEquals("twice in a row", last!!.key, c.key); last = c }) { rnd.nextInt(6) > 0 }
            s = r.into(s)
            for ((k, max) in listOf(Strand.WORDS to Balance.PLAY_WORDS, Strand.KANJI to Balance.PLAY_KANJI, Strand.PATTERNS to Balance.PLAY_PATTERNS)) assertTrue("$k", Course.play(k, s).size <= max + if (k == Strand.KANJI) 0 else 4)   // what a wrong sentence has returned to the play comes over the limit
            val signs = Course.play(Strand.HIRAGANA, s).size + Course.play(Strand.KATAKANA, s).size; most = maxOf(most, signs); assertTrue("letters at once: $signs", signs <= s.letters)
        }
        assertTrue("$most", most in 4..5);
        fun most(limit: Int): Int { var x = Save(met = true, lessons = all, letters = limit, tutorial = Tutorial.OVER); val rnd2 = Random(9); return (0 until 80).maxOf { val r = Round(x, Strand.entries, rnd2); play(r, 0) { rnd2.nextInt(4) > 0 }; x = r.into(x); x.signs.count { !it.value.learnt } } }
        println("Букв в игре сразу, самое большее: при 3 — ${most(3)}, при 5 — ${most(5)}, при 8 — ${most(8)}, при 12 — ${most(12)}, при 20 — ${most(20)}"); assertEquals(3, most(3)); assertTrue(most(12) in 6..12)
        println("За 120 раундов по 10 карточек выучено: букв ${s.signs.count { it.value.learnt }}, слов ${s.words.count { it.value.learnt }}, кандзи ${s.kanji.count { it.value.learnt }}, шаблонов ${s.patterns.count { it.value.learnt }}")
        // words: one step up, one step down
        val w = Save(lessons = all, words = mapOf("mizu" to WordState(3)), signs = "みず".associate { "$it" to WordState(4) }); val r = Round(w, listOf(Strand.WORDS), Random(1))
        while (r.card!!.key != "mizu") { if (r.needsAnswer) r.answer(true, 0); r.next(0) }
        assertTrue(r.card is WordCard.Build); r.answer(false, 0); assertEquals(2, r.into(w).words.getValue("mizu").level)
    }

    private fun states(s: Save, c: Card) = (when (c.strand) { Strand.WORDS -> s.words; Strand.KANJI -> s.kanji; Strand.PATTERNS -> s.patterns; else -> s.signs })[c.key]

    /** What is below is learnt through what is above: 私は学生です is about the pattern, about the word 学生 and about the kanji 学 and 生. */
    @Test fun layers() {
        val gakusei = Words.find("学生"); val pattern = Patterns.byId.getValue("who-role"); val now = 5L
        val words = listOf("私", "母", "父", "先生", "医者").associate { Words.find(it).id to WordState(4) }
        fun save(word: Int, level: Int = 4, kanji: Int = 0) = Save(met = true, tutorial = Tutorial.OVER, lessons = all, signs = Kana.all.associate { it.text to WordState(4) }, words = words + (gakusei.id to WordState(word)), patterns = Patterns.all.associate { it.id to WordState(if (it.id == "who-role") level else 4) }, kanji = if (kanji == 0) emptyMap() else mapOf("学" to WordState(kanji), "生" to WordState(kanji)))
        /** The first card about the word; null — it never came. */
        fun first(s: Save, seed: Int, l: List<Strand> = listOf(Strand.WORDS, Strand.PATTERNS)): Pair<Round, Card>? { val r = Round(s, l, Random(seed)); while (r.card != null) { val c = r.card!!; if (c.key == gakusei.id || c is PhraseCard && gakusei in c.phrase.words) return r to c; if (r.needsAnswer) r.answer(true, now); r.next(now) }; return null }
        fun each(s: Save, l: List<Strand> = listOf(Strand.WORDS, Strand.PATTERNS), check: (Round, Card) -> Unit) { val x = (0..60).mapNotNull { first(s, it, l) }; assertTrue("${x.size}", x.size > 20); for ((r, c) in x) check(r, c) }

        each(save(1)) { _, c -> assertTrue("recognised by itself", c is WordCard.Choice) }
        (0..60).mapNotNull { first(save(3), it)?.second }.let { l -> assertTrue("and spelt in the end, or used once more", l.count { it is WordCard.Build } in l.size / 4..l.size * 3 / 4 && l.all { it is WordCard.Build || it is PhraseCard }) }
        each(save(2)) { r, c -> assertTrue("then used", c is PhraseCard); r.answer(true, now); r.into(save(2)).let { assertEquals(3, it.words.getValue(gakusei.id).level); assertTrue(it.patterns.all { x -> x.value.learnt }) } }
        each(save(2), listOf(Strand.WORDS)) { _, c -> assertTrue("no sentences wanted — by itself", c is WordCard.Choice) }
        each(save(2).copy(patterns = emptyMap(), lessons = emptySet())) { _, c -> assertTrue("no pattern met yet", c is WordCard.Choice) }

        // whose fault is it?
        val p = PhraseDealer(Random(1), save(4)).phrase(pattern).let { pattern.make(Random(1), it.put + ("role" to gakusei)) { true }!! }; val who = p.put.getValue("who"); fun like(id: String, vararg put: Pair<String, Word>) = Patterns.byId.getValue(id).make(Random(1), mapOf(*put)) { true }!!
        assertEquals("another word in the same pattern", listOf(gakusei), p.missed(like("who-role", "who" to who, "role" to Words.find("医者")))); assertEquals("the same words in another one", emptyList<Word>(), p.missed(like("who-too", "who" to who, "role" to gakusei)))
        assertEquals("the wrong tile", listOf(gakusei), p.missed(p.tiles.map { if (it.text == "学生") angr.yaponskiyfarmer.core.read.Ja.word("医者[いしゃ]") else it })); assertEquals("the wrong order", emptyList<Word>(), p.missed(p.tiles.reversed()))
        each(save(2)) { r, _ -> r.answer(false, now, missed = listOf(gakusei)); r.into(save(2)).let { assertEquals("the word goes down", 1, it.words.getValue(gakusei.id).level); assertTrue("the pattern doesn't", it.patterns.all { x -> x.value.learnt }) } }
        each(save(2)) { r, c -> r.answer(false, now); r.into(save(2)).let { assertEquals(2, it.words.getValue(gakusei.id).level); assertEquals("the pattern is in play again", mapOf(c.key to 3), it.patterns.filter { x -> !x.value.learnt }.mapValues { x -> x.value.level }) } }
        val old = save(4, 2); each(old, listOf(Strand.PATTERNS)) { r, c -> assertEquals("who-role", c.key); r.answer(false, now, missed = listOf(gakusei)); assertEquals("a learnt word that was forgotten is in play again", setOf(gakusei.id), Course.play(Strand.WORDS, r.into(old)).keys) }

        // the kanji: not read before they are written over, then read without help; what was read is written next
        fun tile(s: Save) = Glyphs.unaided(p.tiles.first { it.text == "学生" }, s)
        assertEquals(emptyList<String>(), tile(save(4))); assertEquals(emptyList<String>(), tile(save(4, kanji = 1))); assertEquals(listOf("学", "生"), tile(save(4, kanji = 2))); assertEquals("kana has nothing to hide", emptyList<String>(), Glyphs.unaided(p.tiles.last(), save(4, kanji = 4)))
        var read = 0; var alone = 0
        for (seed in 0..200) { val s = save(4, 2, 2); val r = Round(s, listOf(Strand.PATTERNS, Strand.KANJI), Random(seed)); var seen = false; val asked = HashSet<String>()
            while (r.card != null) { val c = r.card!!; if (c is GlyphCard && !c.look && c.key in "学生" && asked.add(c.key)) { if (seen) { read++; assertTrue("read already", c is GlyphCard.Write) } else { alone++; assertFalse(c is GlyphCard.Write) } }; if (c is PhraseCard && gakusei in c.phrase.words) seen = true; if (r.needsAnswer) r.answer(true, now); r.next(now) } }
        assertTrue("$read $alone", read > 20 && alone > 20)
    }

    /** How much of everything: the sentences are no seasoning. */
    @Test fun howMuchGrammar() {
        val all = HashMap<String, Int>(); var phrases = 0; var words = 0; val at = ArrayList<String>()
        for (seed in 1..3) { var s = Save(met = true, tutorial = Tutorial.OVER, seed = seed); val rnd = Random(seed)
            for (n in 0 until 420) { when (val t = Course.next(s)) { is Task.Rest -> break; is Task.Talk -> s = s.copy(lessons = s.lessons + t.lesson.id).finished(lesson = true)
                is Task.Mix -> { val r = Round(s, t.subjects, rnd); play(r, 0, { c -> if (n in 120 until 420) { all.merge(c.strand.name, 1, Int::plus); if (c is PhraseCard) phrases++; words++ } }) { rnd.nextInt(8) > 0 }; s = r.into(s).finished(lesson = false) } }
                if (n % 100 == 99) at += "${n + 1}: слов ${s.words.count { it.value.learnt }}, кандзи ${s.kanji.count { it.value.learnt }}, шаблонов ${s.patterns.count { it.value.learnt }}, уроков грамматики ${s.lessons.count { Lessons.byId.getValue(it).strand == Strand.GRAMMAR }}" } }
        println("Карточек с 120-го по 420-й раунд: $all, предложений ${phrases * 100 / words}%\n  ${at.joinToString("\n  ")}"); assertTrue("${phrases * 100 / words}%", phrases > words * .25)
    }

    /** Everything together: different subjects in one round. */
    @Test fun mixed() {
        val signs = Kana.of(Alphabet.HIRAGANA).filter { it.text !in "ぬむろゆふへぴぷぺぽ" }.take(60).associate { it.text to WordState(4) }
        var s = Save(met = true, lessons = all, signs = signs, words = Words.n5.filter { Kana.readable(it.kana, Save(signs = signs)) }.take(120).associate { it.id to WordState(4) }, kanji = Glyphs.all.take(9).associate { it.text to WordState(4) }, tutorial = Tutorial.OVER)
        val shares = HashMap<Strand, Int>()
        for (n in 0 until 40) { val r = Round(s, Strand.entries, Random(n)); val seen = ArrayList<Card>(); play(r, 1, { seen += it }) { Random(n).nextInt(5) > 0 }; seen.forEach { shares.merge(it.strand, 1, Int::plus) }; assertTrue("of one thing only: ${seen.map { it.strand }}", seen.map { it.strand }.toSet().size >= 3); s = r.into(s) }
        println("Карточек по темам за 40 раундов: $shares")
    }

    /** Only words written with the letters learnt. */
    @Test fun wordsFollowSigns() {
        val s = Save(met = true, lessons = setOf("syllables", "hiragana"), signs = "いますかしはたちわ".associate { "$it" to WordState(4) } + ("く" to WordState(3)), tutorial = Tutorial.OVER)
        val some = Study.ready(s); assertTrue("${some.size}", some.size > 10); for (w in some) assertTrue(w.kana, w.kana.all { "$it" in "いますかしはたちわっ" })
        assertTrue("く is only on its way", some.none { "く" in it.kana }); assertTrue("asked for, but not written yet", Study.next(s.copy(wanted = listOf("neko")))!!.id != "neko")
        assertEquals("what was asked for goes first", some[7].id, Study.next(s.copy(wanted = listOf(some[7].id)))!!.id)
        assertTrue("the letters aren't learnt at all", Study.ready(s.copy(lessons = Lessons.byId.keys).plan(Strand.HIRAGANA, Pace.OFF)!!.plan(Strand.KATAKANA, Pace.OFF)!!).size > 700)
        assertNull("a word met before its letters waits", Course.play(Strand.WORDS, s.copy(words = mapOf("neko" to WordState(2))))["neko"])
        // every word can be written one day: small ィ and っ, too
        val full = s.copy(signs = Kana.all.associate { it.text to WordState(4) }); assertTrue(Words.n5.all { Kana.written(it.kana, full) })
        assertEquals(listOf("が", "つ", "こ", "う"), Kana.signs("がっこう").map { it.text }); assertEquals(listOf("き", "い"), Kana.signs("きいー").map { it.text }); assertEquals(listOf("びょ", "う", "い", "ん"), Kana.signs("びょういん").map { it.text }); assertEquals(listOf("フ", "イ", "ル", "ム"), Kana.signs("フィルム").map { it.text })
    }

    /** Letters against words: up to 12 letters learnt — only letters, then 2 : 1, from 24 — 1 : 1, from 36 — 1 : 2, and so to the end of the katakana. */
    @Test fun lettersAndWords() {
        val order = Random(8).let { rnd -> Alphabet.entries.flatMap { a -> Kana.of(a).filter { it.kind == KanaKind.PLAIN }.shuffled(rnd) + Kana.of(a).filter { it.kind != KanaKind.PLAIN } } }
        // by the letters learnt at the very moment of the card
        val letters = IntArray(4); val words = IntArray(4)
        for (n in listOf(0, 4, 8, 14, 18, 25, 29, 40, 71, 104, 180)) {
            val s = Save(met = true, lessons = all, signs = order.take(n).associate { it.text to WordState(4) }, tutorial = Tutorial.OVER).plan(Strand.KANJI, Pace.OFF)!!.plan(Strand.PATTERNS, Pace.OFF)!!
            for (seed in 0..99) { val rnd = Random(seed); val r = Round(s, Strand.entries.filter { s.learns(it) }, rnd)
                play(r, 0, { val now = r.into(s).signs.count { x -> x.value.learnt }.let { k -> if (k < 12) 0 else if (k < 24) 1 else if (k < 36) 2 else 3 }; if (it is SignCard) letters[now]++ else if (it is WordCard) words[now]++ }) { rnd.nextInt(5) > 0 } }
        }
        val ratio = (0..3).map { words[it] / letters[it].toFloat() }
        println("Слов на букву: до 12 букв — ${ratio[0]}, до 24 — ${ratio[1]}, до 36 — ${ratio[2]}, дальше — ${ratio[3]}")
        assertEquals("only letters", 0, words[0]); for ((i, x) in listOf(0f, .5f, 1f, 2f).withIndex()) assertEquals(x, ratio[i], x * .12f + .0001f)
    }
}
