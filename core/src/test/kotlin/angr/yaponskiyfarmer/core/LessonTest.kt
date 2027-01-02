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
        for (l in Lessons.all) {
            for (h in l.help) assertNotNull("${l.id} → $h", Help.article(h))
            for (w in l.words) assertNotNull("${l.id}: no word $w", Words.byId[w])
            for (w in l.free) assertTrue("${l.id}: $w needs no way in", l.opens.isNotEmpty() && Words.byId[w].let { it != null && l !in Gates.of(it) })
            if (l.opens.isNotEmpty()) assertTrue("${l.id} opens nothing", Gates.held(l) > 0 || Kana.all.any { l in Gates.of(it) } || Glyphs.all.any { l in Gates.of(it) })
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

    /** Two voices: Russian words — to the Russian one, everything Japanese — to the Japanese one, also what is written in Russian letters. */
    @Test fun speech() {
        fun p(x: String) = Speech.parts(x).joinToString(" ") { if (it.japanese) "<${it.text}>" else it.text }
        assertEquals("Не «ту», а **цу**.", Speech.seen("Не «ту», а **цу**{つ}.")); assertEquals("Не ту, а <つ>", p("Не «ту», а **цу**{つ}."))
        assertEquals("Вот: ра, ри, ру! Да", Speech.seen("Вот: ‹ра, ри, ру›{ら、り、る}! Да")); assertEquals("Вот: <ら、り、る> ! Да", p("Вот: ‹ра, ри, ру›{ら、り、る}! Да"))
        assertEquals("«Ватаси ва»", Speech.seen("«Ватаси ва»{私は}")); assertEquals("<私は>", p("«Ватаси ва»{私は}.")); assertEquals("Знак <山> , гора", p("Знак 山, гора"))
        assertEquals("seen, not heard", "Знак 人 тут", Speech.seen("Знак 人{-} тут")); assertEquals("Знак тут", p("Знак 人{-} тут")); assertEquals("without a Japanese voice", "то фу", Speech.parts("«то фу»{とうふ}")[0].seen)
        assertEquals("the name is no mark", "Здравствуйте{, имя}!", Speech.seen("Здравствуйте{, имя}!"))
        var japanese = 0; val odd = ArrayList<String>()
        for (l in Lessons.all + Lessons.hello) {
            val says = l.scenes.flatMap { s -> s.says + s.choice?.options.orEmpty().flatMap { it.says } }
            val written = (says.mapNotNull { it.board }.flatMap { it.rows.flatten() } + l.scenes.flatMap { s -> s.choice?.options.orEmpty().mapNotNull { it.ja } }).map { c -> c.words.joinToString(" ") { it.kiriji ?: it.text } }.filter { it.length > 3 }.toSet()
            for (x in says) {
                assertFalse("${l.id}: ${x.text}", Regex("[‹›]|\\{[^,и]").containsMatchIn(x.text))
                val parts = Speech.parts(Talk.called(x.aloud, "Аня")); japanese += parts.count { it.japanese }
                assertTrue("${l.id}: silent: ${x.text}", parts.isNotEmpty())
                for (y in parts) if (y.japanese) assertTrue("${l.id}: ${y.text}", y.text.none { it in 'а'..'я' }) else assertTrue("${l.id}: ${y.text}", y.text.none { it in 'ぁ'..'ヿ' || it in '一'..'龯' || it == '{' })
                // a Japanese word from the blackboard, said in the line without the mark, would be read with a Russian accent
                for (w in Regex("«([^»]+)»(?!\\{)|\\*\\*([^*]+)\\*\\*(?!\\{)").findAll(x.aloud.replace(Regex("(‹[^›]*›|«[^»]*»)\\{[^}]*\\}"), ""))) { val t = w.value.trim('«', '»', '*').lowercase(); if (t in written) odd += "${l.id}: ${w.value}" }
            }
        }
        println("Японских кусков в репликах: $japanese"); assertEquals(emptyList<String>(), odd)
    }

    /** The first meeting: short, nothing is asked but the name, and the name may be kept. */
    @Test fun hello() {
        val l = Lessons.hello
        assertTrue(l !in Lessons.all && l.tests == 0 && l.words.isEmpty()); assertSame(l, (Course.next(Save()) as Task.Talk).lesson)
        fun play(name: String): Talk { var t = Talk.begin(l); while (!t.over) { if (t.ask != null) { assertSame("the name is wanted", t, t.next()); assertTrue(t.options.isEmpty()) }; t = if (t.ask != null) t.tell(name) else if (t.options.isEmpty()) t.next() else t.pick(t.options[0]) }; return t }
        val told = play(" Аня "); val secret = play("")
        assertEquals("Аня", told.name); assertTrue(told.heard <= 6)
        assertTrue("the voice doesn't get the name", (told.log + Talk.begin(Lessons.all[0], "Аня").log).none { l -> l.aloud.any { "Аня" in it.text || "Аня" in it.seen } })
        assertTrue(told.log.any { it.mine && it.text == "Меня зовут Аня" }); assertTrue(told.log.any { !it.mine && it.text.startsWith("Очень приятно, Аня-сан!") })
        assertTrue(secret.log.none { "сан»" in it.text && "Очень" in it.text }); assertTrue((told.log + secret.log).none { "{" in it.text || it.text.length > 175 })
        assertEquals("both are heard in the chat, in turn", listOf(false, true, false), told.log.take(3).map { it.mine })
        // the name goes into the lessons, too
        assertTrue(Talk.begin(Lessons.all[0], "Аня").log[0].text.startsWith("Проходите, Аня-сан, садитесь")); assertTrue(Talk.begin(Lessons.all[0]).log[0].text.startsWith("Проходите, садитесь"))
    }

    /** The blackboard of a small phone, upright (360 × 640) and lying (640 × 360): every board fits, and the letters can be read. */
    @Test fun boardsFit() {
        var least = 99f; var where = ""
        for ((w, h) in listOf(360f to 640f * .53f - 60, 320f to 320f)) {
            val c = angr.yaponskiyfarmer.core.art.Classroom(w, h)
            for (l in Lessons.all + Lessons.hello) for (s in l.scenes) for (x in s.says + s.choice?.options.orEmpty().flatMap { it.says }) x.board?.let { b ->
                val size = Chalk.size(b, c.right - c.left - 16, c.bottom - c.top - 10)
                if (size < least) { least = size; where = "${l.id}, доска ${c.right - c.left} × ${c.bottom - c.top}" }
                assertTrue("${l.id}: ${x.text} — $size", size >= Chalk.LEAST)
            }
        }
        println("Самые мелкие буквы на доске: $least ($where)")
    }

    @Test fun talk() {
        val l = Lessons.parse("""
# a remark
## a;Урок;макака;о чём
раздел: Проба
ждёт: буквы:5; слова:3
знать: か; yama
""", """
// a remark
## a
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
        assertEquals("Проба", l.group); assertEquals(Teacher.MACAQUE, l.teacher); assertEquals(4, l.needs.size); assertEquals(listOf("か", "山", "yama"), (Lessons.known("か") to Lessons.known("山") to Lessons.known("山:やま")).let { (a, b) -> listOf(a.first, a.second, b) }.map { it!!.key }); assertNull(Lessons.known("нет такого"))
        var t = Talk.begin(l)
        assertEquals("Раз", t.say.text); assertNull(t.board); assertTrue(t.options.isEmpty())
        t = t.next(); assertEquals(Mood.HAPPY, t.say.mood)
        val row = t.board!!.rows.single(); assertEquals(listOf("нэко", "га", "имасу"), row[0].words.map { it.kiriji }); assertEquals(listOf(false, true, false), row[0].words.map { it.mark }); assertEquals("кошка есть", row[0].note); assertEquals("ха", row[1].words[0].kiriji)
        assertSame("an answer is wanted", t, t.next()); assertEquals(2, t.options.size)
        t = t.pick(t.options[0]); assertEquals("Вот что", t.say.text); assertEquals("nothing said is lost", listOf("Раз", "Два", "А что?", "Вот что"), t.log.map { it.text }); assertEquals("the question is gone", listOf("Дальше"), t.options.map { it.text }); assertNotNull("the board stays", t.board)
        t = t.pick(t.options[0]); assertEquals("the scene between is jumped over", "Кто?", t.say.text)
        val wrong = t.pick(t.options[1]); assertEquals("Нет", wrong.say.text); assertEquals("Кто?", wrong.question); assertEquals(1, wrong.options.size)
        val after = wrong.pick(wrong.options[0]).next(); assertTrue(after.over); assertEquals("not at the first try", 0, after.right)
        val right = t.pick(t.options[0]); assertFalse(right.over); assertEquals(1, right.next().right); assertEquals(1f, right.next().part)
    }

    /** Studies with the one button «Учить». Checks on the way that nothing unwanted comes. */
    private fun study(from: Save, rounds: Int, seed: Int = 3): Pair<Save, List<String>> {
        var s = from.copy(seed = seed); val rnd = Random(seed); val log = ArrayList<String>()
        repeat(rounds) { n ->
            val t = Course.next(s)
            assertTrue("the draw holds until the round is over", Course.next(s).let { it::class == t::class })
            when (t) {
                is Task.Talk -> { assertTrue(t.lesson.open(s) && t.lesson.id !in s.lessons && s.learns(t.lesson.strand)); s = s.copy(lessons = s.lessons + t.lesson.id).finished(lesson = true); log += t.lesson.id }
                is Task.Mix -> {
                    val r = Round(s, t.subjects, rnd); assertNotNull("an empty round", r.card)
                    play(r, n.toLong(), { c -> assertTrue("${c.strand} isn't wanted", s.learns(c.strand)) }) { rnd.nextInt(8) > 0 }
                    s = r.into(s).finished(lesson = false)
                    log += "[" + listOfNotNull((r.newSigns.map { it.text } + r.newGlyphs.map { it.text }).joinToString("").ifEmpty { null }, r.newWords.size.let { if (it > 0) "$it сл" else null }, r.newPhrases.size.let { if (it > 0) "$it шаб" else null }, r.learnt.let { if (it > 0) "выучено $it" else null }).joinToString(", ") + "]"
                }
                Task.Rest -> log += "—"
            }
        }
        return s to log
    }

    /** How often the lessons come. */
    @Test fun pace() {
        val new = Save(tutorial = Tutorial.OVER, met = true)
        for (seed in 1..4) {
            val (s, log) = study(new, 1100, seed)
            val end = log.indexOf("—").let { if (it < 0) log.size else it }
            if (seed == 1) println("Начало:\n${log.take(48).chunked(8).joinToString("\n")}")
            val units = Regex("выучено (\\d+)"); var sum = 0; val at = ArrayList<Pair<String, Int>>()
            for (x in log.take(end)) if (x in Lessons.byId) at += x to sum else sum += units.find(x)?.groupValues?.get(1)?.toInt() ?: 0
            val gap = at.filter { it.second in 50..450 }.let { (it.last().second - it.first().second) / (it.size - 1f) }
            println("Урок — сколько выучено к нему: ${at.joinToString { "${it.first} ${it.second}" }}; всего $sum; на урок в середине $gap; всё выучено на $end-м")
            assertEquals("the talks go before everything", listOf("syllables", "hiragana"), log.take(2)); assertTrue(log[2], log[2].startsWith("["))
            assertEquals("every lesson came", Lessons.byId.keys, s.lessons); assertTrue("$gap", gap in 14f..25f); assertTrue("all is learnt for good, and only then it is over", end < log.size && (s.signs + s.words + s.kanji + s.patterns).all { it.value.learnt })
            // two lessons in a row only when nothing else can be done
            assertTrue(log.drop(2).take(200).zipWithNext().none { (a, b) -> a in Lessons.byId && b in Lessons.byId })
        }
    }

    /** Only one thing, or everything but one. */
    @Test fun plans() {
        val new = Save(tutorial = Tutorial.OVER, met = true)
        study(new.only(Strand.WORDS), 60).let { (s, _) -> assertTrue(s.words.size > 60); assertTrue(s.signs.isEmpty() && s.lessons.isEmpty() && s.kanji.isEmpty()) }
        study(new.only(Strand.HIRAGANA), 120).let { (s, log) -> assertTrue("no talks — no gates", log[0].startsWith("[")); assertEquals(104, s.signs.size); assertTrue(s.words.isEmpty() && s.lessons.isEmpty()) }
        study(new.only(Strand.HIRAGANA, Strand.KATAKANA), 260).let { (s, _) -> assertEquals(208, s.signs.size) }
        study(new.only(Strand.IDEAS, Strand.GRAMMAR), 60).let { (s, log) -> assertEquals("one after another, to the end", Lessons.byId.keys, s.lessons); assertTrue("nothing to practise between them", log.none { it.startsWith("[") }) }
        study(new.only(Strand.KANJI), 180).let { (s, log) -> assertTrue(log[0].startsWith("[")); assertEquals(103, s.kanji.size); assertTrue(s.words.isEmpty() && s.signs.isEmpty() && s.lessons.isEmpty()) }
        study(new.plan(Strand.KANJI, Pace.OFF)!!, 700).let { (s, _) -> assertTrue(s.kanji.isEmpty()); assertTrue("the talks about kanji don't wait for them", "whole" in s.lessons) }
        study(new.only(Strand.GRAMMAR, Strand.PATTERNS), 120).let { (s, log) -> assertEquals("desu", log[0]); assertTrue(s.signs.isEmpty()); assertEquals(Lessons.all.filter { it.strand == Strand.GRAMMAR }.map { it.id }.toSet(), s.lessons); assertEquals(Patterns.all.size, s.patterns.size) }
        study(new.plan(Strand.GRAMMAR, Pace.OFF)!!.plan(Strand.PATTERNS, Pace.OFF)!!, 900).let { (s, _) -> assertEquals(Level.ideas.map { it.id }.toSet(), s.lessons); assertEquals(208, s.signs.size); assertTrue(s.patterns.isEmpty()) }
        study(new.plan(Strand.IDEAS, Pace.OFF)!!, 60).let { (s, log) -> assertTrue(log[0], log[0].startsWith("[")); assertTrue("desu" in s.lessons) }
        // more of something is really more of it
        val met = new.copy(lessons = Lessons.byId.keys, signs = Kana.plain(Alphabet.HIRAGANA).associate { it.text to WordState(4) }).only(Strand.HIRAGANA, Strand.KATAKANA, Strand.WORDS)
        fun words(p: Pace) = (1..8).map { seed -> study(met.copy(rounds = seed * 50).plan(Strand.WORDS, p)!!, 40, seed).first.words.size }.average()
        val usual = words(Pace.NORMAL); val more = words(Pace.MORE)
        println("Новых слов за 40 раундов: обычно $usual, чаще $more")
        assertTrue(more > usual * 1.15)
        // one subject has to stay
        assertNull(new.only(Strand.WORDS).plan(Strand.WORDS, Pace.OFF)); assertNotNull(new.only(Strand.WORDS).plan(Strand.WORDS, Pace.MORE))
        assertEquals(listOf(Strand.WORDS), Strand.taught.filter { new.only(Strand.WORDS).learns(it) })
    }

    /** A subject by itself, from the school: what the button there gives. */
    @Test fun alone() {
        val new = Save(tutorial = Tutorial.OVER, met = true)
        assertNull("the talk goes first", Course.only(Strand.HIRAGANA, new)); assertNull(Course.only(Strand.KATAKANA, new)); assertNull("needs words", Course.only(Strand.GRAMMAR, new)); assertNull(Course.only(Strand.PATTERNS, new))
        fun mix(k: Strand, s: Save) = Course.only(k, s) as Task.Mix
        assertEquals("syllables", (Course.only(Strand.IDEAS, new) as Task.Talk).lesson.id); assertNull("words wait for letters", Course.only(Strand.WORDS, new)); assertEquals("but if letters aren't learnt at all", listOf(Strand.WORDS), mix(Strand.WORDS, new.only(Strand.WORDS)).fresh)
        val s = new.copy(lessons = setOf("syllables", "hiragana"))
        assertEquals(listOf(Strand.HIRAGANA), mix(Strand.HIRAGANA, s).fresh); assertNull("the talk goes first", Course.only(Strand.KANJI, s))
        mix(Strand.HIRAGANA, new.copy(signs = mapOf("あ" to WordState(3), "い" to WordState(4)))).let { assertEquals("what is in play, without the learnt", listOf("あ"), it.signs); assertTrue(it.fresh.isEmpty()) }
        assertNull("learnt — nothing to do", Course.only(Strand.HIRAGANA, new.copy(signs = mapOf("い" to WordState(4))))); assertEquals(listOf(Strand.KANJI), mix(Strand.KANJI, s.copy(lessons = s.lessons + "kanji", words = mapOf("yama" to WordState(4)))).fresh)
    }

    /** Where the player is: the strands of N5, the lessons, the points of grammar. */
    @Test fun level() {
        assertEquals(100, Strand.entries.sumOf { it.weight }); assertEquals(Strand.entries.toSet(), Strand.taught.toSet())
        assertEquals(0f, Level.share(Save()), 0f); assertTrue(Level.parts(Save()).all { it.done == 0 && it.all > 0 })
        val full = Save(lessons = Lessons.byId.keys, signs = Kana.all.associate { it.text to WordState() }, words = Words.n5.associate { it.id to WordState() }, kanji = Glyphs.all.associate { it.text to WordState() }, patterns = Patterns.all.associate { it.id to WordState() })
        println("Всё, что есть в игре, — ${(Level.share(full) * 100).toInt()}% пути к N5; грамматики с уроками ${Level.part(Strand.GRAMMAR, full).done} из ${N5.grammar.size}, понятий ${Level.ideas.size}")
        assertTrue(Level.share(full) < 1f)
        val desu = N5.grammar.first { it.id == "desu" }
        assertFalse("half of it", Level.learnt(desu, Save(lessons = setOf("desu")))); assertTrue(Level.learnt(desu, Save(lessons = setOf("desu", "not")))); assertFalse("no lesson yet", Level.learnt(N5.grammar.first { it.id == "sugiru" }, full))
        // the school: what can be taken now, what comes later and what is over — every lesson once
        Level.talks(Save()).let { assertEquals(listOf("syllables"), it.ready.map { l -> l.id }); assertEquals("hiragana", it.later[0].id); assertTrue(it.done.isEmpty()); assertEquals(Lessons.all.size, (it.ready + it.later + it.done).toSet().size) }
        Level.talks(Save(lessons = setOf("syllables", "hiragana"))).let { assertEquals(setOf("sounds", "rolls", "fu"), it.ready.map { l -> l.id }.toSet()); assertEquals(2, it.done.size) }
        assertEquals("only what is studied", setOf(Strand.GRAMMAR), Level.talks(Save().only(Strand.GRAMMAR)).let { it.ready + it.later }.map { it.strand }.toSet())
    }

    /** Words wait for lessons, too: of the adjectives only the simplest come before the lesson about them, and as mere words. */
    @Test fun wordsWait() {
        fun shut(id: String, vararg taken: String) = Gates.shut(Words.byId.getValue(id), Save(lessons = taken.toSet()))?.id
        assertEquals("adjectives", shut("高い:たかい")); assertNull(shut("高い:たかい", "adjectives")); assertEquals("a long one waits for the lesson about length", "long", shut("大きい:おおきい")); assertNull(shut("大きい:おおきい", "long")); assertEquals("verb", shut("買う:かう")); assertNull(shut("食べる:たべる")); assertNull(shut("neko"))
        assertNull("the lessons of grammar aren't wanted", Gates.shut(Words.byId.getValue("高い:たかい"), Save().plan(Strand.GRAMMAR, Pace.OFF)!!))
        for (l in Lessons.all) if (l.opens.isNotEmpty()) println("${l.id}: ждут его ${Kana.all.count { l in Gates.of(it) }} букв и ${Gates.held(l)} слов")
        // only verbs are left to come: the lesson about them is at hand at once
        val some = Save(tutorial = Tutorial.OVER, met = true, lessons = Lessons.byId.keys - "verb", signs = Kana.all.associate { it.text to WordState(4) }, words = Words.n5.filter { w -> Gates.of(w).none { it.id == "verb" } }.associate { it.id to WordState(4) })
        assertEquals("verb", (Course.next(some.copy(lessonAt = Course.units(some) - 1)) as Task.Talk).lesson.id)
        // the way to the next lesson
        val calm = Save(tutorial = Tutorial.OVER, met = true, lessons = setOf("syllables", "hiragana", "sounds", "rolls"), signs = Kana.of(Alphabet.HIRAGANA).take(12).associate { it.text to WordState(4) })
        assertEquals("a lesson was just over", 0f, Course.chance(calm.copy(lessonAt = 12)), 0f); assertTrue("long ago", Course.chance(calm.copy(lessonAt = -40)) == 1f)
        val far = Course.chance(calm.copy(lessonAt = -10)); assertTrue("$far", far > 0 && far < 1)
    }

    @Test fun lessonsGoFirst() {
        fun ready(a: Alphabet, s: Save) = Ways.of(s).ready(Kana.of(a).map { it.item }).map { it.key }.toSet()
        fun lesson(a: Alphabet, s: Save) = Ways.of(s).lesson(Course.items(a.strand, s))?.key
        assertEquals(emptySet<String>(), ready(Alphabet.HIRAGANA, Save())); assertEquals("one after the other", "syllables", lesson(Alphabet.HIRAGANA, Save())); assertEquals("hiragana", lesson(Alphabet.HIRAGANA, Save(lessons = setOf("syllables"))))
        val s = Save(lessons = setOf("syllables", "hiragana"), tutorial = Tutorial.OVER, met = true)
        assertEquals("all the plain ones but those that are a trouble", Kana.plain(Alphabet.HIRAGANA).map { it.text }.toSet() - setOf("ち", "つ", "ふ", "ら", "り", "る", "れ", "ろ", "を"), ready(Alphabet.HIRAGANA, s)); assertEquals(emptySet<String>(), ready(Alphabet.KATAKANA, s)); assertEquals(Alphabet.HIRAGANA, Kana.current(s))
        // strictly: an alphabet begun before there was a school waits for its lesson, too; what is in play goes on
        val old = Save(signs = mapOf("ア" to WordState(3)), tutorial = Tutorial.OVER, met = true)
        assertEquals(emptySet<String>(), ready(Alphabet.KATAKANA, old)); assertEquals(listOf("ア"), (Course.only(Strand.KATAKANA, old) as Task.Mix).signs)
        // when all the rest is learnt and only a lesson is missing, it comes at once
        val rest = s.copy(signs = ready(Alphabet.HIRAGANA, s).associateWith { WordState(4) }); val next = (Course.next(rest) as Task.Talk).lesson.id; assertTrue(next, next in setOf("sounds", "rolls", "fu"))
        assertEquals(setOf("ち", "つ"), ready(Alphabet.HIRAGANA, rest.copy(lessons = rest.lessons + "sounds")))
        assertTrue("letters are in play, there is no room for more — no hurry", Course.next(rest.copy(lessonAt = Course.units(rest) - 1, signs = rest.signs + listOf("い", "ま", "す", "か", "し").associateWith { WordState(2) })) is Task.Mix)
        // を doesn't hold up the others: katakana begins without it, and it comes as soon as its lesson is over
        val full = Save(tutorial = Tutorial.OVER, met = true, lessons = Lessons.byId.keys - "wo", signs = Kana.of(Alphabet.HIRAGANA).filter { it.text != "を" }.associate { it.text to WordState(4) })
        assertEquals(emptySet<String>(), ready(Alphabet.HIRAGANA, full)); assertEquals(Kana.plain(Alphabet.KATAKANA).map { it.text }.toSet() - "ヲ", ready(Alphabet.KATAKANA, full)); assertEquals(setOf("を"), ready(Alphabet.HIRAGANA, full.copy(lessons = Lessons.byId.keys)))
        val all = Save(tutorial = Tutorial.OVER, met = true, lessons = Lessons.byId.keys, signs = Kana.all.associate { it.text to WordState(4) }, words = Words.n5.associate { it.id to WordState(4) }, kanji = Glyphs.all.associate { it.text to WordState(4) }, patterns = Patterns.all.associate { it.id to WordState(4) })
        assertSame("all is learnt", Task.Rest, Course.next(all)); assertEquals(Farm.Hint.WAIT, Farm.hint(all.copy(koto = 99), 1).let { if (it == Farm.Hint.OPEN) Farm.Hint.WAIT else it })
    }
}
