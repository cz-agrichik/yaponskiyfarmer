package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class BookTest {
    @Test fun kanji() {
        assertEquals(103, N5.kanji.map { it.sign }.toSet().size)
        assertEquals(79, N5.kanji.count { it.core })
        for (k in N5.kanji) { assertTrue("${k.sign}: no words", k.words.isNotEmpty()); (k.on + k.kun).forEach { assertTrue(k.kiriji(it).isNotEmpty()) } }
        assertEquals("миццу", N5.kanji.first { it.sign == '三' }.let { it.kiriji(it.kun[0]) })
    }

    @Test fun grammarCoversTheList() {
        assertEquals((1..84).toList(), N5.grammar.flatMap { it.covers }.sorted())
        assertEquals(N5.grammar.size, N5.grammar.map { it.id }.toSet().size)
        for (g in N5.grammar) { assertTrue(g.id, g.text.isNotEmpty() && g.examples.isNotEmpty()) }
    }

    @Test fun everyLinkOpens() {
        val s = Save()
        val all = Help.articles + N5.grammar.map { Help.article("g:${it.id}")!! } + N5.kanji.map { Help.article("k:${it.sign}")!! }
        for (a in all) { assertTrue(a.id, a.blocks(s).isNotEmpty()); for (l in Help.links(a, s)) assertNotNull("${a.id} → $l", Help.article(l)) }
        assertTrue(Help.articles.all { it.group in Help.groups })
        for (l in Form.entries.map { it.article } + Particles.all.values.map { it.article }) assertNotNull(l, Help.article(l))
        assertTrue(Help.search("вода").any { it.id == "k:水" })
        assertTrue(Help.search("дождь").any { it.id == "rain" })
        assertTrue(Help.search("мидзу").any { it.id == "k:水" })
    }

    @Test fun stories() {
        assertEquals(5, Stories.all.size)
        for (st in Stories.all) {
            assertEquals(st.id, 3, st.questions.size)
            for (q in st.questions) assertEquals(3, q.answers.toSet().size)
            for (x in st.sentences) { assertTrue(x.ru.isNotEmpty()); for (t in x.tokens) if (!t.ja.isMark) { assertTrue("${t.ja.text}: no meaning", t.gloss != null || t.particle != null); assertTrue(t.ja.kiriji.none { it in 'ぁ'..'ヶ' || it in '一'..'龯' }) } }
            val outside = st.words.filter { it !in Words.n5 }
            assertTrue("${st.id}: not N5 — $outside", outside.size <= 1)
        }
        val x = Stories.of("house").sentences[1]
        assertEquals("тити то ватаси ва курума дэ мура э икимасу.", Ja.line(x.tokens.map { it.ja }, Script.KIRIJI))
        assertEquals("父と私は車で村へ行きます。", x.say)
        assertEquals("行く", x.tokens.first { it.form == Form.MASU }.word!!.kanji)
    }

    /** The lesson from the first tap to the end, as a player would do it — with mistakes in the cards. */
    @Test fun lesson() {
        for (seed in 0..30) {
            val rnd = Random(seed)
            var now = 1_000L
            var s = Tutorial.start(Save(), now)
            fun put(x: Save) { s = Tutorial.advance(x, now) }
            val seen = ArrayList<Tutorial.Step>()
            var guard = 0
            while (true) {
                val step = Tutorial.step(s) ?: break
                if (seen.lastOrNull() != step) seen += step
                val t = Tutorial.target(s, now)
                assertTrue("stuck on $step", guard++ < 60)
                when (t) {
                    Tutorial.Target.EMPTY_PLOT -> put(Farm.sow(s, Tutorial.square(s, t, now)!!, now)!!)
                    Tutorial.Target.RIPE_PLOT -> put(Farm.harvest(s, Tutorial.square(s, t, now)!!, now)!!)
                    Tutorial.Target.CLOSED_PLOT -> { val i = Tutorial.square(s, t, now)!!; put((Farm.openWithKoto(s, i) ?: Farm.openWithCoins(s, i))!!) }
                    Tutorial.Target.LEARN -> {
                        val r = Study.round(s, now, rnd)
                        while (r.card != null) { if (r.card !is Card.Intro) s = s.copy(koto = s.koto + r.answer(rnd.nextInt(3) > 0, now), words = r.progress); r.next() }
                        put(s)
                    }
                    Tutorial.Target.KANA -> {
                        val r = KanaRound(Alphabet.HIRAGANA, s, now, rnd)
                        while (r.card != null) { if (r.needsAnswer) s = s.copy(koto = s.koto + r.answer(rnd.nextInt(3) > 0, now), signs = r.progress); r.next() }
                        put(s)
                    }
                    Tutorial.Target.RAIN -> put(Farm.rain(s, now)!!)
                    Tutorial.Target.SELL -> put(Farm.sell(s)!!)
                    Tutorial.Target.HELP -> put(s.copy(helpSeen = true))
                    Tutorial.Target.BOOKS, Tutorial.Target.WORDS -> s = Tutorial.understood(s, now)
                    null -> now += 10_000
                }
            }
            assertEquals("every step, in order", Tutorial.Step.entries.toList(), seen)
            assertEquals("one short round of signs is enough for the first plot", listOf("あ", "い"), s.signs.keys.sorted())
            assertEquals(2, s.words.size)
            assertEquals(1, s.bought)
            val koto = s.koto
            s = Tutorial.start(s, now)
            while (Tutorial.step(s) != null) s = Tutorial.understood(s, now)
            assertEquals("again — for free", koto, s.koto)
        }
    }

    @Test fun oldSavesOpen() {
        val old = """{"version":1,"rice":6,"coins":24,"koto":9,"harvests":4,"words":{"mizu":{"level":2,"due":5}}}"""
        val s = Save.fromJson(old)!!
        assertEquals(9, s.koto); assertEquals(Tutorial.NEW, s.tutorial); assertEquals("вода", Words.byId.getValue("mizu").ru)
        assertEquals(s, Save.fromJson(s.toJson()))
        val inLesson = Save.fromJson("""{"version":1,"harvests":4,"rains":1,"sold":12,"tutorial":6,"tutorialPaid":6,"words":{"mizu":{"level":1,"due":5}}}""")!!
        val on = Tutorial.advance(inLesson, 0)
        assertEquals("0.2 → 0.3: only the new step is left before the plot", Tutorial.Step.KANA, Tutorial.step(on))
        assertEquals(Tutorial.OVER, Save.fromJson("""{"version":1,"tutorial":100,"tutorialPaid":9}""")!!.tutorial)
    }
}
