package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.write.Shapes
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class KanjiTest {
    private val taken = angr.yaponskiyfarmer.core.school.Lessons.byId.keys
    private val new = Save(lessons = taken, tutorial = Tutorial.OVER)

    @Test fun course() {
        assertEquals("every kanji of N5 is learnt once", N5.kanji.map { it.sign }.sorted(), Glyphs.all.map { it.sign }.sorted())
        val met = HashSet<Char>()
        for (g in Glyphs.all) {
            met += g.sign
            assertNotNull("${g.text}: no strokes", Shapes.of(g.sign))
            assertTrue("${g.text}: the hint is ${g.hint.length} long", g.hint.length in 10..85)
            assertTrue("${g.text}: examples", g.examples.size in 1..3 && g.examples.all { g.sign in it.signs })
            assertTrue("${g.text}: no word to ask at once", Glyphs.readable(g) { it[0] in met }.isNotEmpty() || Glyphs.steps[g.step].list.any { x -> g.examples.any { x.sign in it.signs } })
            assertTrue("${g.text}: nothing looks like it", Glyphs.alike(g).size >= 2)
        }
        for (s in Glyphs.steps) assertTrue("${s.title}: no lesson ${s.gate}", s.gate in taken)
        // the words that are in the decks sound as they do there
        for (w in Glyphs.words) { val same = Words.all.filter { it.kanji == w.text && it.kana == w.kana }; if (same.isNotEmpty()) assertTrue("${w.text}: ${w.ja.kiriji}, in the deck ${same.map { it.kiriji }}", same.any { it.kiriji == w.ja.kiriji }) }
        println("Кандзи: ${Glyphs.all.size}, слов-примеров ${Glyphs.words.map { it.text }.toSet().size}, черт в среднем ${Glyphs.all.map { Shapes.of(it.sign)!!.strokes.size }.average()}")
    }

    /** The game's own font has every kanji: otherwise the phone takes its own one and, with Russian as its language, may show the Chinese form of 今, 食, 語. */
    @Test fun font() {
        val dir = listOf("../app", "app").map { java.io.File(it, "src/main/res/font") }.firstOrNull { it.isDirectory } ?: return
        val texts = listOf("words/kanji.csv", "words/n5.csv", "words/a1.csv", "words/stories.csv", "kanji/learn.txt", "lessons/writing.txt", "lessons/kanji.txt", "lessons/grammar.txt", "lessons/culture.txt", "grammar/n5.txt", "stories/all.txt").joinToString("") { javaClass.getResourceAsStream("/$it")!!.readBytes().toString(Charsets.UTF_8) }
        val signs = texts.filter { it in '一'..'龯' || it == '々' }.toSet()
        for (f in dir.listFiles()!!) { val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, f); assertEquals("${f.name}: signs missing — cut the font anew, see README", emptyList<Char>(), signs.filter { !font.canDisplay(it) }) }
    }

    private fun play(r: GlyphRound, now: Long, right: () -> Boolean): Int {
        var n = 0; var guard = 0
        while (r.card != null) {
            when (val c = r.card!!) {
                is GlyphCard.Meaning -> { assertEquals(4, c.options.map { it.ru }.toSet().size); assertTrue(c.glyph in c.options) }
                is GlyphCard.Read -> { assertEquals("${c.word} ${c.options}", 4, c.options.toSet().size); assertTrue(c.word.kana in c.options) }
                is GlyphCard.Spell -> { assertEquals(4, c.options.map { c.with(it) }.toSet().size); assertTrue(c.glyph in c.options) }
                else -> {}
            }
            if (r.needsAnswer) { r.answer(right(), now); n++ }
            r.next(); assertTrue(guard++ < 300)
        }
        return n
    }

    @Test fun firstRound() {
        assertTrue("the talk goes first", Glyphs.nextRow(Save()).isEmpty()); assertEquals("kanji", Glyphs.waits(Save()))
        val r = GlyphRound(new, 0, Random(1))
        assertTrue(r.card is GlyphCard.Meet)
        assertEquals("three signs: recognised, read, written", 9, play(r, 0) { true })
        assertEquals(setOf("山", "川", "木"), r.progress.keys); assertEquals(9, r.earned)
        var first = true
        assertEquals("one mistake — one more question", 10, play(GlyphRound(new, 0, Random(2)), 0) { !first.also { first = false } })
    }

    /** What is asked in the words is known; wrong readings are really wrong and look like right ones. */
    @Test fun questions() {
        val rnd = Random(3); var s = new; var n = 0
        val shown = LinkedHashMap<String, List<String>>()
        var day = 0
        while (s.kanji.size < 103 || day < 60) {
            for (k in 0 until 3) {
                val now = day * 86_400_000L + k * 20 * 60_000L
                val r = GlyphRound(s, now, rnd)
                while (r.card != null) {
                    val c = r.card!!
                    val word = when (c) { is GlyphCard.Read -> c.word; is GlyphCard.Spell -> c.word; is GlyphCard.Write -> c.word; else -> null }
                    if (word != null) for (x in word.signs) assertTrue("${word.text}: $x isn't known", "$x" in r.progress || "$x" in s.kanji || Glyphs.nextRow(s).any { it.sign == x })
                    if (c is GlyphCard.Read) {
                        n++; assertEquals("${c.word}: ${c.options}", 4, c.options.toSet().size)
                        for (o in c.options) if (o != c.word.kana) assertTrue("$o is a right reading of ${c.word.text}, too", Words.all.none { it.kanji == c.word.text && it.kana == o } && Glyphs.words.none { it.text == c.word.text && it.kana == o })
                        shown.putIfAbsent("${c.word.text} ${c.word.kana}", c.options - c.word.kana)
                    }
                    if (r.needsAnswer) r.answer(rnd.nextInt(9) > 0, now)
                    r.next()
                }
                s = s.copy(kanji = r.progress)
            }
            assertTrue("never ends", day++ < 200)
        }
        println("Все кандзи за $day дней по 3 подхода; вопросов о чтении $n")
        println(shown.entries.joinToString("; ") { "${it.key}: ${it.value.joinToString(" ")}" })
    }

    @Test fun oldSaves() {
        fun old(s: Save) = Save.fromJson(s.toJson().replace("\"version\":${Save.VERSION}", "\"version\":4"))!!
        assertTrue("kanji come by themselves", old(new).learns(Strand.KANJI))
        assertTrue(old(new.plan(Strand.KATAKANA, Pace.OFF)!!).learns(Strand.KANJI))
        val words = Save(plan = (Strand.taught - Strand.KANJI).associateWith { if (it == Strand.WORDS) Pace.NORMAL else Pace.OFF })
        assertFalse("only words were chosen", old(words).learns(Strand.KANJI)); assertEquals(Save.VERSION, old(words).version)
    }
}
