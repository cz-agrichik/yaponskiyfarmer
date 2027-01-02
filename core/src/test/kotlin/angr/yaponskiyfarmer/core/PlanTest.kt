package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.Particles
import angr.yaponskiyfarmer.core.school.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** The order of learning: there is none, there are only the things each thing stands on (Ways). And a lesson leans on nothing that hasn't been explained. */
class PlanTest {
    private val new = Save(tutorial = Tutorial.OVER, met = true)

    /** A player who studies to the end, one answer of eight is wrong. [each] sees every new thing together with what was known at that moment. */
    private fun study(seed: Int, rounds: Int = 1500, from: Save = new, each: (Item, Save) -> Unit = { _, _ -> }): Pair<Save, List<Item>> {
        var s = from.copy(seed = seed); val rnd = Random(seed); val out = ArrayList<Item>()
        repeat(rounds) { n ->
            when (val t = Course.next(s)) {
                is Task.Rest -> return s to out
                is Task.Talk -> { each(t.lesson.item, s); out += t.lesson.item; s = s.copy(lessons = s.lessons + t.lesson.id).finished(lesson = true) }
                is Task.Mix -> {
                    val r = Round(s, t.subjects, rnd)
                    play(r, n.toLong(), { c ->
                        val x = when (c) { is SignCard.Meet -> c.sign.item; is WordCard.Intro -> c.word.item; is GlyphCard.Meet -> c.glyph.item; is PhraseCard.Show -> c.phrase.pattern.item; else -> null }
                        if (x != null) { each(x, r.into(s)); out += x }
                        if (c is PhraseCard && s.learns(Strand.WORDS)) for (w in c.phrase.words) assertTrue("${c.phrase}: $w is strange", w.item.settled(r.into(s)) || (r.into(s).words[w.id]?.level ?: 0) >= if (c.look) Balance.LEARNT else Balance.FAMILIAR)
                    }) { rnd.nextInt(8) > 0 }
                    s = r.into(s).finished(lesson = false)
                }
            }
        }
        return s to out
    }

    /** The needs go in no circles, and everything can be reached. */
    @Test fun noCircles() {
        val state = HashMap<Item, Int>()
        fun walk(x: Item, path: List<Item>) {
            if (state[x] == 2) return
            assertNotEquals("a circle: ${(path + x).map { it.key }}", 1, state[x]); state[x] = 1
            fun of(n: Need) { when (n) { is Need.One -> walk(n.item, path + x); is Need.Some -> n.of.forEach { walk(it, path + x) }; is Need.Any -> n.ways.flatten().forEach { of(it) }; is Need.Count -> {} } }
            Ways.needs(x).forEach { of(it) }; state[x] = 2
        }
        Ways.all.forEach { walk(it, emptyList()) }
        println("Предметов изучения: ${Ways.all.groupBy { it.sort }.map { "${it.key} ${it.value.size}" }}")
    }

    /** Whatever comes, all it stands on is learnt by then; everything comes in the end; and two players go by different ways. */
    @Test fun everybodyGoesTheirOwnWay() {
        val ways = (1..4).map { seed ->
            val (s, out) = study(seed, each = { x, now -> for (n in Ways.needs(x)) assertTrue("${x.key} came too early", n.met(now)) })
            assertSame("it ends", Task.Rest, Course.next(s)); assertEquals(out.size, out.toSet().size); assertEquals("all came", Ways.all.toSet(), out.toSet())
            out
        }
        fun order(l: List<Item>, k: Sort) = l.filter { it.sort == k }.map { it.key }
        for (k in Sort.entries) assertEquals("$k: everybody has an order of their own", ways.size, ways.map { order(it, k) }.toSet().size)
        assertEquals("but it is always the same for the same player", order(study(2, 60).second, Sort.SIGN), order(ways[1], Sort.SIGN).take(order(study(2, 60).second, Sort.SIGN).size))
        for ((i, w) in ways.withIndex()) println("Игрок ${i + 1}: ${order(w, Sort.LESSON).joinToString(" ")}")
        // «к тому моменту, как мы даём „я — студент“, слова „я“ и „студент“ изучены»
        fun at(w: List<Item>, k: Sort, key: String) = w.indexOfFirst { it.sort == k && it.key == key }
        for (w in ways) { for (x in listOf("私:わたし", "学生:がくせい", "sensei", "chichi")) assertTrue(at(w, Sort.WORD, x) in 0 until at(w, Sort.LESSON, "desu")) }
    }

    /** What lies on the way to the goal comes before what doesn't. */
    @Test fun goalsPull() {
        val s = new.copy(lessons = setOf("syllables", "hiragana")); var near = 0.0; var far = 0.0
        for (seed in 1..40) {
            val x = s.copy(seed = seed); val w = Ways.of(x); assertEquals(Balance.GOALS.size, w.goals.size)
            val way = w.way(w.goals[0]).items; assertTrue("all the sentences begin with this one", w.goals[0].key == "desu" || way.any { it.key == "desu" })
            // of the letters that could come at once: when did they?
            val free = w.ready(Kana.all.map { it.item }); val (_, out) = study(seed, 40, x); val (a, b) = out.filter { it in free }.withIndex().partition { it.value in way }
            if (a.isNotEmpty() && b.isNotEmpty()) { near += a.map { it.index }.average(); far += b.map { it.index }.average() }
        }
        println("Буквы по пути к ближайшей цели приходят в среднем ${(near / 40).toInt()}-ми, остальные ${(far / 40).toInt()}-ми"); assertTrue(near < far * .8)
        // the way to «я — студент» is just what it needs
        val desu = Ways.of(s).way(Lessons.byId.getValue("desu").item).items
        assertTrue(listOf("わ", "た", "し", "が", "く", "せ", "い", "ち").all { k -> desu.any { it.key == k } }); assertTrue("marks" in desu.map { it.key }); assertFalse(desu.any { it.key == "ほ" })
    }

    /** What the player has switched off, nobody waits for. */
    @Test fun nobodyWaitsForTheUnwanted() {
        val noWords = study(3, 400, new.plan(Strand.WORDS, Pace.OFF)!!); assertTrue(noWords.first.words.isEmpty()); assertEquals(Lessons.byId.keys, noWords.first.lessons); assertEquals(Patterns.all.size, noWords.first.patterns.size)
        // a deck switched off: its words are needed by the lessons, but they will never come
        val noFood = study(4, 900, new.copy(off = setOf("start", "people"))); assertEquals(Lessons.byId.keys, noFood.first.lessons); assertTrue("neko" !in noFood.first.words)
        val noGrammar = study(5, 500, new.plan(Strand.GRAMMAR, Pace.OFF)!!); assertTrue("desu" !in noGrammar.first.lessons); assertTrue("the patterns without the talks about them", noGrammar.first.patterns.size > 20)
    }

    // ---------------------------------------------------------------- nothing unexplained

    private fun before(l: Lesson): Set<Lesson> = l.needs.filterIsInstance<Need.One>().filter { it.item.sort == Sort.LESSON }.map { Lessons.byId.getValue(it.item.key) }.flatMap { before(it) + it }.toSet()
    private fun said(l: Lesson): List<String> = l.lines.map { it.text } + l.scenes.flatMap { c -> c.choice?.options.orEmpty().map { it.text } }

    /** A notion is explained first and used afterwards: whoever speaks of the Chinese readings waits for the lesson about them. The colon of the long vowels is a notion, too. */
    @Test fun notionsAreExplainedFirst() {
        val odd = ArrayList<String>()
        for (l in Lessons.all) {
            val known = before(l) + l
            for (x in Lessons.all) for (t in x.terms) if (x !in known) {
                val found = if (t == ":") (said(l).filter { s -> Regex("[а-яё]:[а-яё»*]", RegexOption.IGNORE_CASE).containsMatchIn(s) } + cells(l).flatMap { it.words }.mapNotNull { w -> w.kiriji?.takeIf { ':' in it } })
                    else said(l).filter { Regex("(?<![а-яё])" + Regex.escape(t), RegexOption.IGNORE_CASE).containsMatchIn(it) }
                // two words that look the same: the tail of a name and the reading
                found.filterNot { t == "кун" && l.id == "names" || t == "китайск" && "в слове" in it }.forEach { odd += "${l.id} говорит «$t», а объясняет это ${x.id}: $it" }
            }
            for (s in said(l)) if (Regex("(следующ|прошл|предыдущ)[а-яё]* (урок|раз)", RegexOption.IGNORE_CASE).containsMatchIn(s)) odd += "${l.id}: порядка у уроков нет, а тут — «$s»"
        }
        assertEquals(emptyList<String>(), odd)
    }
    private fun cells(l: Lesson): List<BoardCell> = l.lines.mapNotNull { it.board }.flatMap { it.rows.flatten() } + l.scenes.flatMap { c -> c.choice?.options.orEmpty().mapNotNull { it.ja } }

    /** Every Japanese word in a lesson of grammar is learnt by then — or the lesson itself (or one before it) has brought it. */
    @Test fun grammarSpeaksWithKnownWords() {
        val forms = (Patterns.sets.values.flatten() + Patterns.pairs.values.flatMap { it.keys + it.values.flatten() }).filter { f -> Ja.word(f.markup).kana != f.word.kana }
            .flatMap { f -> (Patterns.ENDS.keys - "hour").map { Ja.word(f.with(it)).kana to f.word } }.groupBy({ it.first }, { it.second })
        val odd = ArrayList<String>()
        for (l in Lessons.all.filter { it.group == Lessons.GRAMMAR }) {
            val known = (before(l) + l); val brought = known.flatMap { it.brings }.toSet()
            val learnt = known.flatMap { it.needs }.filterIsInstance<Need.One>().filter { it.item.sort == Sort.WORD }.map { Words.byId.getValue(it.item.key) }.toSet()
            for (w in cells(l).flatMap { it.words }) { val ja = w.ja ?: continue; if (ja.isMark || ja.text in brought || ja.kana in brought || known.flatMap { it.needs }.any { it is Need.One && it.item.key == ja.text }) continue
                if (learnt.any { it.kana == ja.kana } || forms[ja.kana].orEmpty().any { it in learnt }) continue
                if (Particles.all[ja.text] != null && Lessons.all.none { ja.text in it.brings }) continue
                odd += "${l.id}: ${ja.text} (${w.kiriji})" }
        }
        assertEquals("these words aren't known yet", emptyList<String>(), odd.distinct())
    }

    /** What a lesson asks the player to know is no more than it can: a word that waits for the lesson itself would never come. */
    @Test fun lessonsCanBegin() {
        for (l in Lessons.all) { val w = Ways.of(new).way(l.item); assertTrue("${l.id} waits for itself", l.item !in w.items); assertTrue("${l.id}: ${w.size} things before it", w.size < 130) }
        for (l in Lessons.all.filter { it.group == Lessons.GRAMMAR }) assertTrue("${l.id} explains no sentences", l.patterns.isNotEmpty())
        for (p in Patterns.all) assertTrue("$p has no lesson", Gates.of(p).isNotEmpty())
        println("До урока учить: ${Lessons.all.map { it.id to Ways.of(new).way(it.item).size }.sortedBy { it.second }.joinToString { "${it.first} ${it.second}" }}")
    }

    /** Another language has other troubles and so other lessons: a lesson less, one more, one about something else. Nothing outside its folder has to be changed. */
    @Test fun anotherLanguage() {
        val lessons = """
            ## hello;Hello;олень;The meeting
            раздел: Знакомство
            ## letters;Letters;олень;The sounds fu and ra are at home here, nobody has to explain them
            раздел: Письмо и звуки
            открывает: хирагана; катакана
            ## tones;Tones;макака;A lesson only this language wants
            раздел: Письмо и звуки
            ждёт: letters
            знать: ame
            ## to-be;To be;олень;Of all the grammar only this is a trouble
            раздел: Грамматика
            ждёт: letters
            знать: 私:わたし; sensei
            шаблоны: who-role
        """.trimIndent()
        val talk = { id: String -> "## $id\n: One.\n? Two?\n+ Yes\n  :) Right.\n- No\n  : Wrong.\n" }
        val read = Tongue.read
        Tongue.read = { path -> when { path == "xx/lessons.txt" -> lessons; path == "xx/lessons/hello.txt" -> "## hello\n: Hi.\n"; path == "xx/lessons/writing.txt" -> talk("letters") + talk("tones"); path == "xx/lessons/grammar.txt" -> talk("to-be"); path.startsWith("xx/lessons/") -> ""; else -> read(path.replace("xx/", "ru/")) } }
        Tongue.code = "xx"
        try {
            assertEquals(3, Lessons.all.size); assertNull("fu waits for nobody", Gates.shut(Kana.byText.getValue("ふ"), new.copy(lessons = setOf("letters")))); assertTrue("nor do the patterns", Gates.of(Patterns.byId.getValue("object")).isEmpty())
            val (s, out) = study(7); assertEquals("letters", out[0].key); assertEquals(setOf("letters", "tones", "to-be"), s.lessons); assertEquals("everything is learnt in the end", Ways.all.toSet(), out.toSet())
            assertTrue("no lesson speaks about two readings, so they are no secret", Glyphs.both(new))
        } finally { Tongue.code = "ru"; Tongue.read = read }
        assertEquals(56, Lessons.all.size)
    }
}
