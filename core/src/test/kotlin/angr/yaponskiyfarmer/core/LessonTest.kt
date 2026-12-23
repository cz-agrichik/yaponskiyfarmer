package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.Help
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.school.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class LessonTest {
    /** Asks about everything, answers right. */
    private fun curious(l: Lesson): Talk { var t = Talk.begin(l); while (!t.over) t = if (t.options.isEmpty()) t.next() else t.pick(t.options.firstOrNull { it.aside } ?: t.options.first { it.right || !it.aside && t.options.none { o -> o.right } }); return t }

    @Test fun scripts() {
        assertEquals(Lessons.all.size, Lessons.byId.size)
        val before = HashSet<String>()
        for (l in Lessons.all) {
            for (n in l.needs) if (n is Need.Lesson) assertTrue("${l.id}: ${n.id} goes later or isn't there", n.id in before)
            before += l.id
            for (h in l.help) assertNotNull("${l.id} → $h", Help.article(h))
            for (w in l.words) assertNotNull("${l.id}: no word $w", Words.byId[w])
            assertTrue("${l.id}: nothing to answer", l.tests > 0)
            assertTrue(l.id, l.title.length <= 32 && l.about.length <= 70)
            val labels = l.scenes.mapNotNull { it.label }
            for (s in l.scenes) {
                val to = s.choice?.options.orEmpty().mapNotNull { it.to } + listOfNotNull(s.to)
                assertTrue("${l.id}: no scene for $to", labels.containsAll(to))
                s.choice?.let { c ->
                    assertTrue("${l.id}: ${c.options.size} answers", c.options.size in 1..4)
                    if (c.test) { assertEquals("${l.id}: one right answer", 1, c.options.count { it.right }); assertTrue("${l.id}: why wrong?", c.options.all { it.says.isNotEmpty() }) }
                    else assertTrue("${l.id}: no way on", c.options.any { !it.aside })
                }
                for (x in s.says + s.choice?.options.orEmpty().flatMap { it.says }) {
                    assertTrue("${l.id}: long (${x.text.length}): ${x.text}", x.text.length <= 175)
                    assertEquals("${l.id}: ** ${x.text}", 0, x.text.split("**").size % 2 - 1)
                    x.board?.let { b -> assertTrue("${l.id}: ${b.rows.size} rows", b.rows.size in 1..3 && b.rows.all { it.size in 1..5 }) }
                }
            }
            val t = curious(l)
            assertTrue("${l.id}: ${t.heard} lines of the teacher, ${t.said} of the player", t.heard <= Talk.LINES && t.said <= Talk.LINES)
            assertEquals("everything right at once", l.tests, t.right)
        }
        val signs = Lessons.all.flatMap { l -> l.scenes.flatMap { s -> (s.says + s.choice?.options.orEmpty().flatMap { it.says }).mapNotNull { it.board }.flatMap { it.rows.flatten() } + s.choice?.options.orEmpty().mapNotNull { it.ja } } }
        for (c in signs) for (w in c.words) if (w.kiriji != null) assertTrue(w.text, w.kiriji!!.none { it in 'ぁ'..'ヿ' || it in '一'..'龯' })
        println("Уроков ${Lessons.all.size}; самый длинный — ${Lessons.all.maxOf { curious(it).heard }} реплик учителя, ${Lessons.all.maxOf { curious(it).said }} ученика")
    }

    /** The blackboard of a small phone, upright (360 × 640) and lying (640 × 360): every board fits, and the letters can be read. */
    @Test fun boardsFit() {
        var least = 99f; var where = ""
        for ((w, h) in listOf(360f to 640f * .53f - 60, 320f to 320f)) {
            val c = angr.yaponskiyfarmer.core.art.Classroom(w, h)
            for (l in Lessons.all) for (s in l.scenes) for (x in s.says + s.choice?.options.orEmpty().flatMap { it.says }) x.board?.let { b ->
                val size = Chalk.size(b, c.right - c.left - 16, c.bottom - c.top - 10)
                if (size < least) { least = size; where = "${l.id}, доска ${c.right - c.left} × ${c.bottom - c.top}" }
                assertTrue("${l.id}: ${x.text} — $size", size >= Chalk.LEAST)
            }
        }
        println("Самые мелкие буквы на доске: $least ($where)")
    }

    @Test fun talk() {
        val l = Lessons.parse("""
# Проба
## a;Урок;макака;о чём
= нужно: desu буквы:5 слова:3
: Раз
[ねこ !が います = кошка есть; は{ха}]
:) Два
>? А что?
  : Вот что
> Дальше -> end
@ skipped
: Мимо
@ end
? Кто?
+ Кошка
  :) Да
- [いぬ]
  :o Нет
""").single()
        assertEquals("Проба", l.group); assertEquals(Teacher.MACAQUE, l.teacher); assertEquals(3, l.needs.size)
        var t = Talk.begin(l)
        assertEquals("Раз", t.say.text); assertNull(t.board); assertTrue(t.options.isEmpty())
        t = t.next(); assertEquals(Mood.HAPPY, t.say.mood)
        val row = t.board!!.rows.single(); assertEquals(listOf("нэко", "га", "имасу"), row[0].words.map { it.kiriji }); assertEquals(listOf(false, true, false), row[0].words.map { it.mark }); assertEquals("кошка есть", row[0].note); assertEquals("ха", row[1].words[0].kiriji)
        assertSame("an answer is wanted", t, t.next()); assertEquals(2, t.options.size)
        t = t.pick(t.options[0]); assertEquals("Вот что", t.say.text); assertEquals("the question is gone", listOf("Дальше"), t.options.map { it.text }); assertNotNull("the board stays", t.board)
        t = t.pick(t.options[0]); assertEquals("the scene between is jumped over", "Кто?", t.say.text)
        val wrong = t.pick(t.options[1]); assertEquals("Нет", wrong.say.text); assertEquals("Кто?", wrong.question); assertEquals(1, wrong.options.size)
        val after = wrong.pick(wrong.options[0]).next(); assertTrue(after.over); assertEquals("not at the first try", 0, after.right)
        val right = t.pick(t.options[0]); assertFalse(right.over); assertEquals(1, right.next().right); assertEquals(1f, right.next().part)
    }

    /** Studies with the one button «Учить», eight times a day. Checks on the way that nothing goes before what it depends on and nothing unwanted comes. */
    private fun study(from: Save, days: Int, seed: Int = 3): Pair<Save, List<String>> {
        var s = from; val rnd = Random(seed); val log = ArrayList<String>(); val day = 86_400_000L
        for (d in 0 until days) repeat(8) { n ->
            val now = d * day + n * 11 * 60_000L
            val t = Course.next(s, now)
            assertTrue("the draw holds until the round is over", Course.next(s, now + 1000).let { it::class == t::class })
            when (t) {
                is Task.Talk -> { assertTrue(t.lesson.open(s) && t.lesson.id !in s.lessons && s.learns(t.lesson.strand)); s = s.copy(lessons = s.lessons + t.lesson.id).finished(t.lesson.strand); log += t.lesson.id }
                is Task.Signs, is Task.Early -> {
                    val alphabet = if (t is Task.Signs) t.alphabet else (t as Task.Early).strand.alphabet
                    if (t is Task.Early) assertTrue("${t.strand} isn't wanted", s.learns(t.strand))
                    if (t is Task.Early && t.strand == Strand.KANJI) { s = kanji(s, t, now, rnd); log += "кандзи~" }
                    else if (alphabet == null) { s = words(s, now, rnd).finished(Strand.WORDS); log += "слова~" } else {
                        assertTrue("$alphabet isn't wanted", s.learns(alphabet.strand))
                        val row = (t as? Task.Signs)?.row.orEmpty()
                        val r = KanaRound(alphabet, s, now, rnd, row.isNotEmpty()); assertNotNull("an empty round", r.card)
                        while (r.card != null) { if (r.needsAnswer) r.answer(rnd.nextInt(8) > 0, now); r.next() }
                        assertEquals("the task told the truth", row.map { it.text }.toSet(), r.newSigns.map { it.text }.toSet())
                        if (s.learns(Strand.IDEAS)) for (x in r.newSigns) assertTrue("${x.text} before its lesson", Course.gate(x.alphabet, x.kind) in s.lessons)
                        s = s.copy(signs = r.progress).finished(alphabet.strand); log += if (t is Task.Early) "буквы~" else row.joinToString("") { it.text }.ifEmpty { "буквы" }
                    }
                }
                is Task.Words -> { assertTrue(s.learns(Strand.WORDS)); s = words(s, now, rnd).finished(Strand.WORDS); log += "слова" }
                is Task.Kanji -> { assertTrue(s.learns(Strand.KANJI)); s = kanji(s, t, now, rnd); log += t.row.joinToString("") { it.text }.ifEmpty { "кандзи" } }
                Task.Rest -> log += "—"
            }
        }
        return s to log
    }
    private fun kanji(s: Save, t: Task, now: Long, rnd: Random): Save {
        val row = (t as? Task.Kanji)?.row.orEmpty()
        val r = GlyphRound(s, now, rnd, row.isNotEmpty()); assertNotNull("an empty round", r.card)
        while (r.card != null) { if (r.needsAnswer) r.answer(rnd.nextInt(8) > 0, now); r.next() }
        assertEquals("the task told the truth", row.map { it.text }.toSet(), r.newGlyphs.map { it.text }.toSet())
        if (s.learns(Strand.IDEAS)) for (x in r.newGlyphs) assertTrue("${x.text} before its lesson", Glyphs.steps[x.step].gate in s.lessons)
        return s.copy(kanji = r.progress).finished(Strand.KANJI)
    }
    private fun words(s: Save, now: Long, rnd: Random): Save {
        val r = Study.round(s, now, rnd); assertNotNull("an empty round", r.card)
        while (r.card != null) { if (r.card !is Card.Intro) r.answer(rnd.nextInt(8) > 0, now); r.next() }
        return s.copy(words = r.progress)
    }

    @Test fun road() {
        val new = Save(tutorial = Tutorial.OVER)
        for (seed in 1..6) {
            val (s, log) = study(new.copy(rounds = seed * 100), 120, seed)
            if (seed == 1) println("Первые дни: ${log.take(60)}; за 120 дней букв ${s.signs.size}, слов ${s.words.size}, кандзи ${s.kanji.size}, больше всего подряд одного и того же: ${longest(log.take(500))}")
            assertEquals("the talks go before everything", listOf("syllables", "hiragana", "あいうえお"), log.take(3))
            assertEquals("every lesson came", Lessons.byId.keys, s.lessons); assertEquals("every sign came", Kana.all.size, s.signs.size)
            assertTrue("words come, too: ${s.words.size}", s.words.size > 350); assertEquals("every kanji came", 103, s.kanji.size)
            if (seed <= 2) println("Когда что: первый кандзи на ${log.indexOf("山川木") / 8 + 1}-й день, последний на ${log.indexOf("多少").let { if (it < 0) log.indexOfLast { x -> x.any { c -> c in '一'..'龯' } } else it } / 8 + 1}-й; катакана с ${log.indexOf("アイウエオ") / 8 + 1}-го по ${log.indexOf("ピャピュピョ") / 8 + 1}-й; последний урок на ${log.indexOfLast { it in Lessons.byId } / 8 + 1}-й")
            assertTrue("$log", "—" !in log)
        }
    }
    private fun longest(l: List<String>): Int { var best = 0; var n = 0; for (i in l.indices) { n = if (i > 0 && l[i] == l[i - 1]) n + 1 else 1; best = maxOf(best, n) }; return best }

    /** Only one thing, or everything but one. */
    @Test fun plans() {
        val new = Save(tutorial = Tutorial.OVER)
        assertTrue(study(new.only(Strand.WORDS), 60).second.all { it.startsWith("слова") })
        study(new.only(Strand.HIRAGANA), 40).let { (s, log) -> assertEquals("no talks — no gates", "あいうえお", log[0]); assertEquals(104, s.signs.size); assertTrue(s.words.isEmpty() && s.lessons.isEmpty()) }
        study(new.only(Strand.HIRAGANA, Strand.KATAKANA), 60).let { (s, log) -> assertEquals(208, s.signs.size); assertTrue("hiragana first", log.indexOf("アイウエオ") > log.indexOf("わをん")) }
        study(new.only(Strand.IDEAS, Strand.GRAMMAR), 5).let { (s, log) -> assertEquals("one after another, to the end", Lessons.byId.keys, s.lessons); assertEquals(Lessons.all.size, log.indexOf("—")) }
        study(new.only(Strand.KANJI), 60).let { (s, log) -> assertEquals("山川木", log[0]); assertEquals(103, s.kanji.size); assertTrue(s.words.isEmpty() && s.signs.isEmpty() && s.lessons.isEmpty()) }
        study(new.plan(Strand.KANJI, Pace.OFF)!!, 60).let { (s, _) -> assertTrue(s.kanji.isEmpty()); assertTrue("the talks about kanji don't wait for them", "whole" in s.lessons) }
        study(new.only(Strand.GRAMMAR), 3).let { (s, log) -> assertEquals("desu", log[0]); assertEquals(Lessons.all.filter { it.strand == Strand.GRAMMAR }.map { it.id }.toSet(), s.lessons) }
        study(new.plan(Strand.GRAMMAR, Pace.OFF)!!, 120).let { (s, _) -> assertEquals(Level.ideas.map { it.id }.toSet(), s.lessons); assertEquals(208, s.signs.size) }
        study(new.plan(Strand.IDEAS, Pace.OFF)!!, 60).let { (s, log) -> assertEquals("あいうえお", log[0]); assertTrue("desu" in s.lessons) }
        // more of something is really more of it: two weeks after the plain hiragana, words against letters
        val met = new.copy(lessons = Lessons.byId.keys, signs = Kana.plain(Alphabet.HIRAGANA).associate { it.text to WordState(4, Long.MAX_VALUE) }).only(Strand.HIRAGANA, Strand.KATAKANA, Strand.WORDS)
        fun words(p: Pace) = (1..8).map { seed -> study(met.copy(rounds = seed * 50).plan(Strand.WORDS, p)!!, 14, seed).first.words.size }.average()
        val usual = words(Pace.NORMAL); val more = words(Pace.MORE)
        println("Новых слов за две недели: обычно $usual, чаще $more")
        assertTrue(more > usual * 1.15)
        // one subject has to stay
        assertNull(new.only(Strand.WORDS).plan(Strand.WORDS, Pace.OFF)); assertNotNull(new.only(Strand.WORDS).plan(Strand.WORDS, Pace.MORE))
        assertEquals(listOf(Strand.WORDS), Strand.taught.filter { new.only(Strand.WORDS).learns(it) })
        assertTrue(Level.road(new.only(Strand.GRAMMAR)).all { it is Level.Stop.Talk && it.lesson.group == Lessons.GRAMMAR }); assertTrue(Level.road(new.only(Strand.WORDS)).isEmpty())
    }

    /** A subject by itself, from the school: what the button there gives. */
    @Test fun alone() {
        val new = Save(tutorial = Tutorial.OVER)
        assertNull("the talk goes first", Course.only(Strand.HIRAGANA, new, 0)); assertNull(Course.only(Strand.KATAKANA, new, 0)); assertNull("needs words", Course.only(Strand.GRAMMAR, new, 0))
        assertEquals("syllables", (Course.only(Strand.IDEAS, new, 0) as Task.Talk).lesson.id); assertTrue("words may be asked for at any time", (Course.only(Strand.WORDS, new, 0) as Task.Words).fresh)
        val s = new.copy(lessons = setOf("syllables", "hiragana"))
        assertEquals(5, (Course.only(Strand.HIRAGANA, s, 0) as Task.Signs).row.size)
        assertTrue(Course.only(Strand.HIRAGANA, new.copy(signs = mapOf("あ" to WordState(3, 99))), 0) is Task.Early); assertNull("the talk goes first", Course.only(Strand.KANJI, s, 0))
        assertEquals("山川木", (Course.only(Strand.KANJI, s.copy(lessons = s.lessons + "kanji"), 0) as Task.Kanji).row.joinToString("") { it.text }); assertTrue(Course.only(Strand.KANJI, new.copy(kanji = mapOf("山" to WordState(3, 99))), 0) is Task.Early)
    }

    /** Where the player is: the strands of N5, the road, the points of grammar. */
    @Test fun level() {
        assertEquals(100, Strand.entries.sumOf { it.weight })
        assertEquals(0f, Level.share(Save()), 0f); assertTrue(Level.parts(Save()).all { it.done == 0 && it.all > 0 })
        val full = Save(lessons = Lessons.byId.keys, signs = Kana.all.associate { it.text to WordState() }, words = Words.n5.associate { it.id to WordState() }, kanji = Glyphs.all.associate { it.text to WordState() })
        println("Всё, что есть в игре, — ${(Level.share(full) * 100).toInt()}% пути к N5; грамматики с уроками ${Level.part(Strand.GRAMMAR, full).done} из ${N5.grammar.size}, понятий ${Level.ideas.size}")
        assertTrue(Level.share(full) < 1f); assertTrue(Level.road.all { Level.done(it, full) })
        val desu = N5.grammar.first { it.id == "desu" }
        assertFalse("half of it", Level.learnt(desu, Save(lessons = setOf("desu")))); assertTrue(Level.learnt(desu, Save(lessons = setOf("desu", "not")))); assertFalse("no lesson yet", Level.learnt(N5.grammar.first { it.id == "tai" }, full))
        val stops = Level.road.map { when (it) { is Level.Stop.Talk -> it.lesson.id; is Level.Stop.Signs -> it.signs[0].text; is Level.Stop.Kanji -> it.list[0].text } }
        println("Дорога: $stops")
        assertEquals(listOf("syllables", "hiragana", "あ", "strokes", "sounds", "voiced", "が"), stops.take(7)); assertEquals(Lessons.all.size + 8, stops.size); assertEquals(listOf("kanji", "山"), stops.filter { it == "kanji" || it == "山" })
    }

    @Test fun lessonsGoFirst() {
        assertTrue(Kana.nextRow(Alphabet.HIRAGANA, Save()).isEmpty()); assertEquals("hiragana", Kana.waits(Alphabet.HIRAGANA, Save()))
        val s = Save(lessons = setOf("syllables", "hiragana"), tutorial = Tutorial.OVER)
        assertEquals("あ", Kana.nextRow(Alphabet.HIRAGANA, s)[0].text); assertEquals("katakana", Kana.waits(Alphabet.KATAKANA, s)); assertEquals(Alphabet.HIRAGANA, Kana.current(s))
        // strictly: an alphabet begun before there was a school waits for its lesson, too; what is known is only repeated
        val old = Save(signs = mapOf("ア" to WordState(3, 0)), tutorial = Tutorial.OVER)
        assertTrue(Kana.nextRow(Alphabet.KATAKANA, old).isEmpty()); assertEquals(1, (Course.only(Strand.KATAKANA, old, 1) as Task.Signs).due)
        assertEquals("the lessons are switched off", 4, Kana.nextRow(Alphabet.KATAKANA, old.plan(Strand.IDEAS, Pace.OFF)!!).size)
        // a whole round of old things is waiting — first they
        val words = Words.n5.take(20).associate { it.id to WordState(2, 0) }
        val ready = s.copy(signs = Kana.plain(Alphabet.HIRAGANA).associate { it.text to WordState(3, Long.MAX_VALUE) })
        assertEquals(20, (Course.next(ready.copy(words = words), 1) as Task.Words).due)
        assertEquals("あいうえお", (Course.next(s.copy(words = mapOf("mizu" to WordState(1, 0))), 1) as Task.Signs).row.joinToString("") { it.text })
        assertTrue("nothing to do", Course.next(Save(tutorial = Tutorial.OVER, lessons = Lessons.byId.keys, signs = Kana.all.associate { it.text to WordState(5, 9) }, words = Words.n5.associate { it.id to WordState(5, 9) }, kanji = Glyphs.all.associate { it.text to WordState(5, 9) }), 1) is Task.Early)
    }
}
