package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.school.Lessons
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** The patterns of sentences: every sentence they can give is right in both languages, as far as a machine can see. */
class PatternTest {
    private val full = Save(met = true, tutorial = Tutorial.OVER, lessons = Lessons.byId.keys, signs = Kana.all.associate { it.text to WordState(4) })

    /** Every filling has its translation; no two sentences of a pattern mean the same. */
    @Test fun every() {
        var all = 0
        for (p in Patterns.all) {
            val l = p.every().toList(); all += l.size
            assertTrue("$p: ${l.size} sentences", l.size >= if (p.slots.isEmpty()) 1 else 2)
            assertTrue(p.title, p.title.length in 3..45); for (x in p.slots) assertTrue(x.label.isNotEmpty())
            for (x in l) {
                assertFalse("$x", Regex("[\\[\\]/]").containsMatchIn(x.ru)); assertTrue("$x", x.ru.first().isUpperCase() && x.ru.last() in ".?" && x.ru.length <= 75); assertFalse("$x", "  " in x.ru)
                assertEquals("$x: a word twice", x.sentence.tokens.mapNotNull { it.word }.size, x.words.size)
                for (t in x.sentence.tokens) assertTrue("$x: ${t.ja.text} isn't explained", t.ja.isMark || t.gloss != null || t.particle != null)
                assertTrue(x.same(x.tiles)); assertEquals("$x: a question is a question", x.ru.endsWith("?"), x.tiles.last().text == "か")
            }
            assertEquals("$p: two mean the same", emptyList<String>(), l.groupBy { it.ru }.filter { (_, v) -> v.map { it.text }.toSet().size > 1 }.keys.toList())
        }
        println("Шаблонов ${Patterns.all.size}, предложений из них выходит $all, слов в них ${Patterns.words.size}")
    }

    /** By hand: both sides of some. */
    @Test fun known() {
        fun say(id: String, vararg put: Pair<String, String>) = Patterns.byId.getValue(id).make(Random(1), put.associate { it.first to Words.find(it.second) }) { true }!!.let { "${it.text} ${it.ru}" }
        assertEquals("私は学生です Я — студент.", say("who-role", "who" to "私", "role" to "学生")); assertEquals("母は学生です Мама — студентка.", say("who-role", "who" to "母", "role" to "学生"))
        assertEquals("猫です Это кошка.", say("it-is", "any" to "猫")); assertEquals("いいえ猫です Нет, это кошка.", say("yes-it-is", "yesno" to "いいえ", "any" to "猫"))
        assertEquals("父は明日来ます Папа придёт завтра.", say("does-when", "kin" to "父", "when" to "明日", "act" to "来る")); assertEquals("父は毎日来ます Папа приходит каждый день.", say("does-when", "kin" to "父", "when" to "毎日", "act" to "来る"))
        assertEquals("母は水を飲みました Мама пила воду.", say("who-did", "kin" to "母", "object" to "飲む", "object>" to "水")); assertEquals("この車は新しいです Эта машина новая.", say("quality-is", "kono" to "この", "quality" to "新しい", "quality>" to "車"))
        assertEquals("昨日は寒かったです Вчера было холодно.", say("felt", "feel" to "寒い")); assertEquals("誰の靴ですか Чьи это ботинки?", say("whose-q", "own" to "靴")); assertEquals("塩じゃありません砂糖です Это не соль. Это сахар.", say("not-but", "dish#1" to "塩", "dish#2" to "砂糖"))
        // what comes before て melts, each verb in its own way
        fun te(w: String) = (Patterns.pairs.values.flatMap { it.keys } + Patterns.sets.values.flatten()).first { it.word === Words.find(w) }.let { angr.yaponskiyfarmer.core.read.Ja.word(it.with("te")).kana }
        assertEquals("たべて みて のんで よんで かって まって かいて きいて つくって けして およいで いって かえって ぬいで おきて かりて あびて".split(" ") - "あびて", "食べる 見る 飲む 読む 買う 待つ 書く 聞く 作る 消す 泳ぐ 行く 帰る 脱ぐ 起きる 借りる".split(" ").map(::te))
        assertEquals("水を飲んでもいいですか Можно выпить воду?", say("may-q", "object" to "飲む", "object>" to "水")); assertEquals("今四時半です Сейчас половина пятого.", say("now-half", "clock" to "四:よん")); assertEquals("母は英語が上手です Мама хорошо говорит по-английски.", say("good-at", "kin" to "母", "skill" to "英語"))
        assertEquals("学校の前に母がいます Перед школой мама.", say("in-front", "bld" to "学校", "kin" to "母")); assertEquals("起きて本を読みます Я встаю и читаю книгу.", say("chain-day", "first" to "起きる", "busy" to "読む", "busy>" to "本"))
        // where words may wander, and where they may not
        fun free(id: String, order: List<Int>, vararg put: Pair<String, String>) = Patterns.byId.getValue(id).make(Random(1), put.associate { it.first to Words.find(it.second) }) { true }!!.let { x -> x.same(order.map { x.tiles[it] }) }
        assertTrue("父と公園に — 公園に父と", free("with-go", listOf(2, 3, 0, 1, 4))); assertFalse("肉と魚を is not 魚を肉と", free("and-food", listOf(2, 3, 0, 1, 4))); assertFalse("見てもいい holds together", free("may-q", listOf(2, 3, 0, 1, 4, 5, 6)))
        assertFalse("what was first is first: 手を洗ってご飯を is not 洗ってご飯を手を", free("chain-wash", listOf(2, 3, 4, 0, 1, 5))); assertFalse("食べに is the aim, 魚を goes with it", free("go-errand", listOf(2, 3, 0, 1, 4))); assertTrue("猫より犬は", free("bigger", listOf(2, 3, 0, 1, 4, 5)))
        // the words may change places, if the sense stays
        val p = Patterns.byId.getValue("who-goes").make(Random(1), mapOf("kin" to "友達", "when" to "明日", "go>" to "村", "go" to "行く").mapValues { Words.find(it.value) }) { true }!!; val t = p.tiles
        assertEquals("友達は明日村に行きます", p.text); assertTrue("another order, the same sense", p.same(listOf(t[3], t[4], t[2], t[0], t[1], t[5]))); assertFalse(p.same(listOf(t[0], t[4], t[2], t[3], t[1], t[5]))); assertFalse("the verb is last", p.same(listOf(t[5]) + t.dropLast(1)))
    }

    /** It comes when its lesson is over and there is something to put in its places; then — by the same four levels as a word, and every time with other words. */
    @Test fun levels() {
        val p = Patterns.byId.getValue("who-role"); fun open(s: Save) = Ways.of(s).open(p.item)
        val words = listOf("私", "母", "学生", "先生").associate { Words.find(it).id to WordState(4) }; val s = full.copy(words = words)
        assertTrue(open(s)); assertFalse("not without the lesson", open(s.copy(lessons = emptySet()))); assertFalse("one word is no choice", open(s.copy(words = words - Words.find("先生").id))); assertFalse("nor half learnt", open(s.copy(words = words + (Words.find("先生").id to WordState(3))))); assertFalse("nor without the letters", open(s.copy(signs = s.signs - "で")))
        var x = s.only(Strand.PATTERNS).copy(lessons = Lessons.byId.keys); x = x.copy(plan = s.plan, patterns = mapOf("who-role" to WordState(1))); val seen = ArrayList<String>(); val kinds = ArrayList<String>()
        for (n in 0 until 30) { val r = Round(x, listOf(Strand.PATTERNS), Random(n)); play(r, 0, { c -> if (c.key == "who-role") { seen += (c as PhraseCard).phrase.ru; kinds += c::class.simpleName!! }; for (w in (c as PhraseCard).phrase.words) assertTrue("$w isn't learnt", w.id in words) }); x = r.into(x); if (x.patterns.getValue("who-role").learnt) break }
        assertTrue(x.patterns.getValue("who-role").learnt); assertEquals(listOf("Meaning", "Build", "Build"), kinds); assertTrue("$seen", seen.toSet().size >= 2)
    }

    /** The wrong answers are near: the same words or the same pattern. */
    @Test fun wrongAnswersAreNear() {
        val s = full.copy(words = Words.all.associate { it.id to WordState(4) }, patterns = Patterns.all.associate { it.id to WordState(4) }); var near = 0; var all = 0
        for (seed in 0..20) { val d = PhraseDealer(Random(seed), s); for (p in Patterns.all) { val c = d.meaning(d.phrase(p)) as PhraseCard.Meaning; assertEquals(4, c.options.map { it.ru }.toSet().size); for (o in c.options) if (o !== c.phrase) { all++; if (o.pattern === p || o.words.any { it in c.phrase.words }) near++ } } }
        println("Неверных ответов, похожих на верный: ${near * 100 / all}%"); assertTrue(near > all * .9)
        for (p in Patterns.all.take(12)) println("  " + (PhraseDealer(Random(5), s).let { it.meaning(it.phrase(p)) } as PhraseCard.Meaning).let { c -> "${c.phrase.tiles.joinToString(" ") { it.kiriji }}: ${c.options.joinToString(" / ") { it.ru }}" })
    }
}
