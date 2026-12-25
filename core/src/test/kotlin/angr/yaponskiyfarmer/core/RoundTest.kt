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
            is PhraseCard.Build -> { assertEquals(c.phrase.tiles.size + 2, c.tiles.size); assertTrue(c.phrase.same(c.phrase.tiles)) }
            else -> assertTrue("$c wants an answer?", c.look || c is SignCard.Write || c is GlyphCard.Write)
        }
        each(c)
        if (r.needsAnswer) { r.answer(right(c), now); n++ }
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
        assertEquals("shown once", r.newSigns.size, seen.count { it is SignCard.Meet }); assertTrue(r.newSigns.map { it.text }.joinToString(""), "いますかし".startsWith(r.newSigns.joinToString("") { it.text }))
        // left right after it was shown: next time it is traced, not shown again
        val half = Round(s, listOf(Strand.HIRAGANA), Random(1)); half.next(0); val h = half.into(s)
        assertEquals(1, h.signs.values.single().level); val again = ArrayList<Card>(); play(Round(h, listOf(Strand.HIRAGANA), Random(2)), 1, { again += it })
        assertEquals("い", again.first { it is SignCard.Trace }.key); assertTrue(again.none { it is SignCard.Meet && it.key == "い" })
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
            val learnt = (s.signs + s.words + s.kanji + s.phrases).filter { it.value.level >= 4 }.keys
            val r = Round(s, Strand.entries, rnd); var last: Card? = null
            play(r, n.toLong(), { c -> assertFalse("${c.key} is learnt already", c.key in learnt); if (last != null && !last!!.look && !c.look) assertNotEquals("twice in a row", last!!.key, c.key); last = c }) { rnd.nextInt(6) > 0 }
            s = r.into(s)
            for ((k, max) in listOf(Strand.WORDS to Balance.PLAY_WORDS, Strand.KANJI to Balance.PLAY_KANJI, Strand.GRAMMAR to Balance.PLAY_PHRASES)) assertTrue("$k", Course.play(k, s).size <= max)
            val signs = Course.play(Strand.HIRAGANA, s).size + Course.play(Strand.KATAKANA, s).size; most = maxOf(most, signs); assertTrue("letters at once: $signs", signs <= s.letters)
        }
        assertTrue("$most", most in 4..5);
        fun most(limit: Int): Int { var x = Save(met = true, lessons = all, letters = limit, tutorial = Tutorial.OVER); val rnd2 = Random(9); return (0 until 80).maxOf { val r = Round(x, Strand.entries, rnd2); play(r, 0) { rnd2.nextInt(4) > 0 }; x = r.into(x); x.signs.count { !it.value.learnt } } }
        println("Букв в игре сразу, самое большее: при 3 — ${most(3)}, при 5 — ${most(5)}, при 8 — ${most(8)}, при 12 — ${most(12)}, при 20 — ${most(20)}"); assertEquals(3, most(3)); assertTrue(most(12) in 6..12)
        println("За 120 раундов по 10 карточек выучено: букв ${s.signs.count { it.value.learnt }}, слов ${s.words.count { it.value.learnt }}, кандзи ${s.kanji.count { it.value.learnt }}, предложений ${s.phrases.count { it.value.learnt }}")
        // words: one step up, one step down
        val w = Save(lessons = all, words = mapOf("mizu" to WordState(3)), signs = "みず".associate { "$it" to WordState(4) }); val r = Round(w, listOf(Strand.WORDS), Random(1))
        while (r.card!!.key != "mizu") { if (r.needsAnswer) r.answer(true, 0); r.next(0) }
        assertTrue(r.card is WordCard.Build); r.answer(false, 0); assertEquals(2, r.into(w).words.getValue("mizu").level)
    }

    /** Everything together: different subjects in one round. */
    @Test fun mixed() {
        val signs = Kana.order.getValue(Alphabet.HIRAGANA).take(60).associate { it.text to WordState(4) }
        var s = Save(met = true, lessons = all, signs = signs, words = Words.n5.filter { Kana.readable(it.kana, Save(signs = signs)) }.take(120).associate { it.id to WordState(4) }, kanji = Glyphs.all.take(9).associate { it.text to WordState(4) }, tutorial = Tutorial.OVER)
        val shares = HashMap<Strand, Int>()
        for (n in 0 until 40) { val r = Round(s, Strand.entries, Random(n)); val seen = ArrayList<Card>(); play(r, 1, { seen += it }) { Random(n).nextInt(5) > 0 }; seen.forEach { shares.merge(it.strand, 1, Int::plus) }; assertTrue("of one thing only: ${seen.map { it.strand }}", seen.map { it.strand }.toSet().size >= 3); s = r.into(s) }
        println("Карточек по темам за 40 раундов: $shares")
    }

    /** Only words written with the letters learnt; a sentence — too, and its one new word comes in the cards next. */
    @Test fun wordsFollowSigns() {
        val s = Save(met = true, lessons = setOf("syllables", "hiragana"), signs = "いますかしはたちわ".associate { "$it" to WordState(4) } + ("く" to WordState(3)), tutorial = Tutorial.OVER)
        val some = Study.fresh(s, 700); assertTrue("${some.size}", some.size > 10); for (w in some) assertTrue(w.kana, w.kana.all { "$it" in "いますかしはたちわっ" })
        assertTrue("く is only on its way", some.none { "く" in it.kana }); assertTrue("asked for, but not written yet", Study.fresh(s.copy(wanted = listOf("neko")), 1).single().id != "neko")
        assertEquals("what was asked for goes first", some[7].id, Study.fresh(s.copy(wanted = listOf(some[7].id)), 1).single().id)
        assertTrue("the letters aren't learnt at all", Study.fresh(s.copy(lessons = Lessons.byId.keys).plan(Strand.HIRAGANA, Pace.OFF)!!.plan(Strand.KATAKANA, Pace.OFF)!!, 900).size > 700)
        assertNull("a word met before its letters waits", Course.play(Strand.WORDS, s.copy(words = mapOf("neko" to WordState(2))))["neko"])
        // every word can be written one day: small ィ and っ, too
        val full = s.copy(signs = Kana.all.associate { it.text to WordState(4) }); assertTrue(Words.n5.all { Kana.written(it.kana, full) })
        val q = full.copy(lessons = Lessons.byId.keys, words = mapOf(Phrases.all[0].words[0].id to WordState(4)))
        assertTrue("two new words are too many", Phrases.fresh(q, 90).let { l -> l.isNotEmpty() && l.all { x -> x.words.count { it.id !in q.words } <= 1 } }); assertTrue("not without the lesson", Phrases.fresh(q.copy(lessons = emptySet()), 90).isEmpty()); assertTrue("nor without the letters", Phrases.fresh(q.copy(signs = s.signs), 90).isEmpty())
        val r = Round(q, listOf(Strand.GRAMMAR), Random(1)); val first = (r.card as PhraseCard.Show).phrase; r.next(0)
        assertEquals(first.words.map { it.id }.filter { it !in q.words }, r.into(q).wanted); assertEquals(1, r.into(q).phrases.size)
    }

    /** Letters against words: up to 12 letters learnt — only letters, then 2 : 1, from 24 — 1 : 1, from 36 — 1 : 2, and so to the end of the katakana. */
    @Test fun lettersAndWords() {
        val order = Kana.order.getValue(Alphabet.HIRAGANA) + Kana.order.getValue(Alphabet.KATAKANA)
        // by the letters learnt at the very moment of the card
        val letters = IntArray(4); val words = IntArray(4)
        for (n in listOf(0, 4, 8, 14, 18, 25, 29, 40, 71, 104, 180)) {
            val s = Save(met = true, lessons = all, signs = order.take(n).associate { it.text to WordState(4) }, tutorial = Tutorial.OVER).plan(Strand.KANJI, Pace.OFF)!!.plan(Strand.GRAMMAR, Pace.OFF)!!
            for (seed in 0..99) { val rnd = Random(seed); val r = Round(s, Strand.entries.filter { s.learns(it) }, rnd)
                play(r, 0, { val now = r.into(s).signs.count { x -> x.value.learnt }.let { k -> if (k < 12) 0 else if (k < 24) 1 else if (k < 36) 2 else 3 }; if (it is SignCard) letters[now]++ else if (it is WordCard) words[now]++ }) { rnd.nextInt(5) > 0 } }
        }
        val ratio = (0..3).map { words[it] / letters[it].toFloat() }
        println("Слов на букву: до 12 букв — ${ratio[0]}, до 24 — ${ratio[1]}, до 36 — ${ratio[2]}, дальше — ${ratio[3]}")
        assertEquals("only letters", 0, words[0]); for ((i, x) in listOf(0f, .5f, 1f, 2f).withIndex()) assertEquals(x, ratio[i], x * .12f + .0001f)
    }

    @Test fun phrases() {
        assertEquals(Phrases.all.size, Phrases.byId.size); assertEquals("two mean the same", emptyList<String>(), Phrases.all.groupBy { it.ru }.filter { it.value.size > 1 }.keys.toList())
        val lessons = Lessons.all.filter { it.strand == Strand.GRAMMAR }.map { it.id }
        assertEquals("every lesson of grammar has its sentences", lessons, Phrases.all.map { it.lesson }.distinct())
        for (l in lessons) assertTrue(l, Phrases.all.count { it.lesson == l } >= 8)
        for (p in Phrases.all) for (t in p.sentence.tokens) assertTrue("$p: ${t.ja.text}", t.ja.isMark || t.gloss != null || t.particle != null)
        val p = Phrases.all.first { it.id == "明日友達が村に来ます" }
        val (tomorrow, friend, ga, village, ni) = p.tiles; val come = p.tiles.last()
        assertTrue("another order, the same sense", p.same(listOf(village, ni, tomorrow, friend, ga, come))); assertFalse(p.same(listOf(friend, ni, tomorrow, village, ga, come))); assertFalse("the verb is last", p.same(listOf(come, tomorrow, friend, ga, village, ni)))
        println("Предложений: ${Phrases.all.size}, разных слов в них ${Phrases.all.flatMap { it.words }.distinct().size}")
    }
}
