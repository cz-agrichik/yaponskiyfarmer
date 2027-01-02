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
    private val new = Save(lessons = taken, tutorial = Tutorial.OVER, met = true)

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
        for (g in Glyphs.all) assertTrue("${g.text}: no lesson", Gates.of(g).isNotEmpty())
        // the words that are in the decks sound as they do there
        for (w in Glyphs.words) { val same = Words.all.filter { it.kanji == w.text && it.kana == w.kana }; if (same.isNotEmpty()) assertTrue("${w.text}: ${w.ja.kiriji}, in the deck ${same.map { it.kiriji }}", same.any { it.kiriji == w.ja.kiriji }) }
        println("Кандзи: ${Glyphs.all.size}, слов-примеров ${Glyphs.words.map { it.text }.toSet().size}, черт в среднем ${Glyphs.all.map { Shapes.of(it.sign)!!.strokes.size }.average()}")
    }

    /** The game's own font has every kanji: otherwise the phone takes its own one and, with Russian as its language, may show the Chinese form of 今, 食, 語. */
    @Test fun font() {
        val dir = listOf("../app", "app").map { java.io.File(it, "src/main/res/font") }.firstOrNull { it.isDirectory } ?: return
        val texts = listOf("words/kanji.csv", "words/n5.csv", "words/a1.csv", "words/stories.csv", "kanji/learn.txt", "kanji/alike.txt", "words/kana.txt", "ru/lessons.txt", "grammar/particles.txt", "ru/lessons/writing.txt", "ru/lessons/kanji.txt", "ru/lessons/grammar.txt", "ru/lessons/culture.txt", "ru/lessons/hello.txt", "grammar/n5.txt", "stories/all.txt", "patterns/all.txt", "village/treats.txt", "village/chats.txt").joinToString("") { javaClass.getResourceAsStream("/$it")!!.readBytes().toString(Charsets.UTF_8) }.replace(Regex("(?<=[\\p{L}»›*:])\\{[^}\\n]*\\}"), "")   // what is only heard isn't drawn
        val signs = texts.filter { it in '一'..'龯' || it == '々' }.toSet()
        for (f in dir.listFiles()!!) { val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, f); assertEquals("${f.name}: signs missing — cut the font anew, see README", emptyList<Char>(), signs.filter { !font.canDisplay(it) }) }
    }

    @Test fun firstRound() {
        val all = Glyphs.all.map { it.item }
        assertNull("the talk goes first", Ways.of(Save()).next(all)); assertEquals("its own word goes first, too", emptyList<Item>(), Ways.of(new).ready(all))
        val s = new.copy(words = mapOf("yama" to WordState(4)), signs = mapOf("や" to WordState(4), "ま" to WordState(4))); assertEquals(listOf("山"), Ways.of(s).ready(all).map { it.key })
        val r = Round(s, listOf(Strand.KANJI), Random(1))
        assertEquals("山", (r.card as GlyphCard.Meet).key); r.next(0); assertTrue(r.card is GlyphCard.Trace); r.next(0); assertEquals(2, r.into(s).kanji.getValue("山").level)
    }

    /** What is asked in the words is known; wrong readings are really wrong and look like right ones. */
    @Test fun questions() {
        val rnd = Random(3); var s = new.only(Strand.KANJI).copy(lessons = taken); var n = 0
        val shown = LinkedHashMap<String, List<String>>()
        var day = 0
        while (s.kanji.size < 103 || s.kanji.values.any { !it.learnt }) {
            val r = Round(s, listOf(Strand.KANJI), rnd)
            play(r, 0, { c ->
                val word = when (c) { is GlyphCard.Read -> c.word; is GlyphCard.Spell -> c.word; else -> null }
                val known = r.into(s).kanji.keys
                if (word != null) for (x in word.signs) assertTrue("${word.text}: $x isn't known", "$x" in known)
                if (c is GlyphCard.Read) {
                    n++
                    for (o in c.options) if (o != c.word.kana) assertTrue("$o is a right reading of ${c.word.text}, too", Words.all.none { it.kanji == c.word.text && it.kana == o } && Glyphs.words.none { it.text == c.word.text && it.kana == o })
                    shown.putIfAbsent("${c.word.text} ${c.word.kana}", c.options - c.word.kana)
                }
            }) { rnd.nextInt(9) > 0 }
            s = r.into(s).finished(lesson = false)
            assertTrue("never ends", day++ < 400)
        }
        println("Все кандзи — за $day раундов; вопросов о чтении $n")
        println(shown.entries.joinToString("; ") { "${it.key}: ${it.value.joinToString(" ")}" })
    }

    /** Before it is explained why one sign is read in two ways, only the Japanese reading is shown. */
    @Test fun oneReadingAtFirst() {
        val s = new.copy(lessons = taken - "readings", words = Words.all.associate { it.id to WordState(4) }, signs = Kana.all.associate { it.text to WordState(4) }, kanji = Glyphs.steps[0].list.associate { it.text to WordState(3) })
        val fire = Glyphs.byText.getValue("火"); assertEquals(listOf("火"), Glyphs.examples(fire, s).map { it.text }); assertEquals(listOf("火", "火山"), Glyphs.examples(fire, s.copy(lessons = taken)).map { it.text })
        for (seed in 0..30) play(Round(s, listOf(Strand.KANJI), Random(seed)), 0, { c -> when (c) { is GlyphCard.Read -> c.word; is GlyphCard.Spell -> c.word; is GlyphCard.Write -> c.word; else -> null }?.let { assertTrue("$it", it.japanese) } })
    }

    @Test fun oldSaves() {
        fun old(s: Save) = Save.fromJson(s.toJson().replace("\"version\":${Save.VERSION}", "\"version\":4"))!!
        assertTrue("kanji come by themselves", old(new).learns(Strand.KANJI))
        assertTrue(old(new.plan(Strand.KATAKANA, Pace.OFF)!!).learns(Strand.KANJI))
        val words = Save(plan = (Strand.taught - Strand.KANJI).associateWith { if (it == Strand.WORDS) Pace.NORMAL else Pace.OFF })
        assertFalse("only words were chosen", old(words).learns(Strand.KANJI)); assertEquals(Save.VERSION, old(words).version)
    }
}
