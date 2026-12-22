package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.learn.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

private val FIRST = Words.decks[0].words

class LearnTest {
    /** Written by hand by the Polivanov tables — not by the code under test. */
    private val expected = """
        комэ мидзу иэ яма хана ину хаха тити кодомо гохан нэко кава амэ сора ки мура мити отя тамаго сакана
        тори ясай кудамоно нику аса ёру кё: асита хито томодати сэнсэй гакко: хон намаэ курума тэ мэ кадзэ юки цуки
    """.trim().split(Regex("\\s+"))

    @Test fun kirijiOfTheDeck() = assertEquals(expected, FIRST.map { it.kiriji })

    @Test fun kirijiRules() {
        val t = mapOf("とうきょう" to "то:кё:", "きょうと" to "кё:то", "にっぽん" to "ниппон", "しんぶん" to "симбун", "まっちゃ" to "маття",
            "じゅうじゅつ" to "дзю:дзюцу", "てんいん" to "тэнъин", "コーヒー" to "ко:хи:", "おねえさん" to "онэ:сан", "ざっし" to "дзасси", "よこはま" to "ёкохама", "えいが" to "эйга")
        for ((kana, cyr) in t) assertEquals(kana, cyr, Kiriji.of(kana))
        // seams, adjectives, borrowed sounds, は read as «ва»
        val u = mapOf("びょう|いん" to "бё:ин", "おおきい" to "о:кий", "あたらしい" to "атарасий", "ほしい" to "хосий", "いい" to "ии", "いいえ" to "ииэ", "ちいさい" to "ти:сай", "おおい" to "о:й",
            "す|う" to "суу", "き|いろ" to "кииро", "フィルム" to "фируму", "パーティー" to "па:ти:", "フォーク" to "фо:ку", "こんにちは*" to "коннитива", "じゃあ" to "дзя:", "お|いしい" to "оисий", "いいます" to "иимасу")
        for ((kana, cyr) in u) assertEquals(kana, cyr, Kiriji.of(kana))
        assertEquals(listOf("гак", "ко:"), Kiriji.syllables("がっこう"))
        assertEquals(listOf("сэн", "сэй"), Kiriji.syllables("せんせい"))
    }

    @Test fun deckIsClean() {
        val d = FIRST
        assertEquals(40, d.size)
        assertEquals(40, d.map { it.id }.toSet().size)
        assertEquals("two words read the same", 40, d.map { it.kiriji }.toSet().size)
        assertEquals("two words mean the same", 40, d.map { it.ru }.toSet().size)
    }

    @Test fun wholeList() {
        val d = Words.all
        assertEquals(d.size, d.map { it.id }.toSet().size)
        assertEquals("two words mean the same", emptyList<String>(), d.groupBy { it.ru }.filter { it.value.size > 1 }.keys.toList())
        assertTrue("the N5 list: ${Words.n5.size}", Words.n5.size in 700..800)
        assertTrue(Words.decks.all { it.words.isNotEmpty() && it.title.isNotEmpty() })
        assertTrue("a reading aloud", d.all { it.say.isNotEmpty() })
    }

    /** What the reader asked to remember comes first; a deck switched off doesn't come at all. */
    @Test fun pool() {
        val rice = Words.all.first { it.kanji == "田んぼ" }
        val s = Save(wanted = listOf(rice.id), off = setOf("start"))
        assertEquals(rice, (Study.round(s, 0, Random(1)).card as Card.Intro).word)
        assertTrue(Study.pool(s).none { it in FIRST })
        assertTrue("words of the stories don't come unasked", rice !in Study.pool(Save()))
        val r = Study.round(Save(tutorial = Tutorial.Step.LEARN.ordinal), 0, Random(1))
        assertEquals("the lesson's round is short", 4, play(r, 0))
    }

    private fun play(r: Round, now: Long, right: (Card) -> Boolean = { true }): Int {
        var n = 0
        while (r.card != null) {
            val c = r.card!!
            when (c) {
                is Card.Intro -> {}
                is Card.Choice -> { assertEquals(4, c.options.map { it.ru }.toSet().size); assertTrue(c.word in c.options) }
                is Card.Build -> { assertEquals(c.word.syllables.size + 2, c.tiles.size); assertTrue(c.tiles.containsAll(c.word.syllables)) }
            }
            if (c !is Card.Intro) { r.answer(right(c), now); n++ }
            r.next()
            assertTrue("the round must end", n < 200)
        }
        return n
    }

    @Test fun firstRound() {
        val r = Round(FIRST, emptyMap(), 0, Random(1))
        assertTrue(r.card is Card.Intro)
        assertEquals(8, play(r, 0))
        assertEquals(8, r.earned)
        assertEquals(4, r.progress.size)
        assertTrue(r.progress.values.all { it.level == 1 && it.due == Balance.repeatAfter(1) })
    }

    @Test fun mistakesComeBack() {
        val seen = HashSet<Card>()
        val wrongOnce = HashSet<String>()
        val r = Round(FIRST, emptyMap(), 0, Random(2))
        val n = play(r, 0) { c -> seen.add(c); !wrongOnce.add(c.word.id) }
        assertEquals("each of 4 words was wrong once and asked again", 12, n)
        assertEquals("a mistake takes nothing away", 8, r.earned)
    }

    /** A month of learning, a few rounds a day: all 40 words get met and climb to the top, whatever the luck. */
    @Test fun monthOfLearning() {
        for (seed in 0..20) {
            val rnd = Random(seed)
            var words: Map<String, WordState> = emptyMap()
            for (day in 0 until 60) for (k in 0 until 4) {
                val now = day * 86_400_000L + k * 20 * 60_000L
                val r = Round(FIRST, words, now, rnd)
                assertNotNull(r.card)
                play(r, now) { rnd.nextInt(10) > 0 }
                words = r.progress
                assertTrue(words.values.count { it.level <= 1 } <= 40)
            }
            assertEquals(40, words.size)
            assertTrue("seed $seed: ${words.values.count { it.level >= 4 }}", words.values.count { it.level >= 4 } >= 30)
        }
    }
}
