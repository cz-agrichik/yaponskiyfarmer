package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.*
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Talk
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
        for (l in Form.all.map { it.article } + Particles.all.values.map { it.article }) assertNotNull(l, Help.article(l))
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
        assertEquals("行く", x.tokens.first { it.form?.code == "masu" }.word!!.kanji)
    }

    /** The lesson from the first tap to the end, as a player would do it — with mistakes in the cards. */
    @Test fun lesson() {
        for (seed in 0..30) {
            val rnd = Random(seed)
            var now = 1_000L
            var s = Tutorial.start(Farm.grow(Orders.fill(Save()), now), now)
            fun put(x: Save) { s = Tutorial.advance(x, now) }
            val seen = ArrayList<Tutorial.Step>()
            var guard = 0
            while (true) {
                val step = Tutorial.step(s) ?: break
                if (seen.lastOrNull() != step) seen += step
                val t = Tutorial.target(s, now)
                assertTrue("stuck on $step", guard++ < 60)
                when (t) {
                    Tutorial.Target.RIPE_PLOT -> put(Farm.harvest(s, Tutorial.square(s, t, now)!!, now)!!)
                    Tutorial.Target.CLOSED_PLOT -> { val i = Tutorial.square(s, t, now)!!; put((Farm.landWithKoto(s, i) ?: Farm.landWithCoins(s, i))!!) }
                    Tutorial.Target.BARE_PLOT -> { val rice = Seed(Crop.RICE); if (s.seeds(rice) == 0) { assertEquals("only here one has to buy", Tutorial.Step.SHOP, step); put(Farm.buySeeds(s, rice, 5)!!) } else put(Farm.sow(s, Tutorial.square(s, t, now)!!, rice, now)!!) }
                    // only the first meeting with the teacher; no studying before the very end
                    Tutorial.Target.SCHOOL -> {
                        assertSame(Lessons.hello, (Course.next(s) as Task.Talk).lesson)
                        var x = Talk.begin(Lessons.hello)
                        while (!x.over) x = if (x.ask != null) x.tell(if (seed % 2 == 0) "Аня" else "") else if (x.options.isEmpty()) x.next() else x.pick(x.options.random(rnd))
                        put(s.copy(met = true, koto = s.koto + Balance.KOTO_HELLO))
                    }
                    Tutorial.Target.STUDY -> { assertEquals("not before the farm is shown", Tutorial.Step.GOAL, step); s = Tutorial.understood(s, now) }
                    Tutorial.Target.RAIN -> put(Farm.rain(s, now)!!)
                    Tutorial.Target.ORDERS -> put(Orders.deliver(s, s.orders.indices.first { Orders.ready(s, s.orders[it], now) }, now)!!)
                    Tutorial.Target.HELP -> put(s.copy(helpSeen = true))
                    Tutorial.Target.MISSION -> s = Tutorial.understood(s, now)
                    null -> if (step.note) s = Tutorial.understood(s, now) else now += 10_000
                }
            }
            // slow ones find the rice ripe before the rain: they gather it, and the next is rained on
            if (seed == 0) { val late = s.copy(tutorial = 1, rains = 0, plots = s.plots.map { if (it.bed != null) it.copy(sownAt = 0) else it }, koto = 99); assertEquals(Tutorial.Step.RAIN, Tutorial.step(Tutorial.advance(late, 9_999_999))); assertEquals(Tutorial.Target.RIPE_PLOT, Tutorial.target(late, 9_999_999)) }
            assertEquals("every step, in order", Tutorial.Step.entries.toList(), seen)
            assertTrue("nothing had to be studied", s.lessons.isEmpty() && s.signs.isEmpty() && s.words.isEmpty()); assertEquals("and now the first lesson", "syllables", (Course.next(s) as Task.Talk).lesson.id)
            assertEquals(1, s.bought); assertEquals("the new square is sown, too", 5, s.beds(Crop.RICE)); assertEquals(1, s.deliveries)
            // a new farm for one who knows something already and learns only words: nothing stops the lesson
            if (seed < 5) {
                val x = Tutorial.start(Farm.grow(Orders.fill(s.copy(words = Words.n5.take(9).associate { it.id to WordState(1, 0) }).only(Strand.WORDS).newGame()), now), now)
                assertEquals("the teacher is known", Tutorial.Step.RAIN, Tutorial.step(x)); assertTrue(Course.next(x) is Task.Mix)
            }
            val koto = s.koto
            s = Tutorial.start(s, now)
            while (Tutorial.step(s) != null) s = Tutorial.understood(s, now)
            assertEquals("again — for free", koto, s.koto)
        }
    }

    @Test fun oldSavesOpen() {
        val old = """{"version":1,"rice":6,"coins":24,"koto":9,"harvests":4,"words":{"mizu":{"level":2,"due":5}}}"""
        val s = Save.fromJson(old)!!
        assertEquals("petals are worth five times less", 45, s.koto); assertEquals(Tutorial.NEW, s.tutorial); assertEquals("вода", Words.byId.getValue("mizu").ru)
        assertEquals(s, Save.fromJson(s.toJson()))
        val inLesson = Save.fromJson("""{"version":1,"harvests":4,"rains":1,"sold":12,"tutorial":6,"tutorialPaid":6,"words":{"mizu":{"level":1,"due":5}}}""")!!
        val on = Tutorial.advance(inLesson, 0)
        assertEquals("what was done counts, the teacher is known to whoever has studied", Tutorial.Step.LAND, Tutorial.step(on)); assertTrue(on.met); assertFalse(Save.fromJson("""{"version":5,"harvests":4}""")!!.met)
        // 0.3 → 0.4: every open square was a paddy
        val v3 = Save.fromJson("""{"version":2,"rice":7,"coins":31,"harvests":10,"sold":23,"tutorial":7,"tutorialPaid":7,"rains":1,"signs":{"あ":{"level":1,"due":5}},"words":{"mizu":{"level":1,"due":5}},"plots":[${List(36) { if (it in setOf(2, 8, 13, 14, 15)) """{"open":true,"sownAt":5}""" else "{}" }.joinToString(",")}]}""")!!
        assertEquals(5, v3.beds(Crop.RICE)); assertEquals(1, v3.bought); assertEquals(5L, v3.plots[8].sownAt); assertEquals(7, v3.has(Crop.RICE)); assertEquals(31, v3.coins)
        assertEquals("what was harvested counts for the mission", 30, Missions.grown(v3)); assertEquals("steps came and went before what is paid", 6, v3.tutorialPaid)
        assertEquals("it ripened while the game was closed", Look.RIPE, Farm.look(v3, 8, 10_000_000))
        assertEquals("the lesson goes on from the first thing not done", Tutorial.Step.MISSION, Tutorial.step(Tutorial.advance(v3.copy(lessons = setOf("hiragana"), plots = v3.plots.map { it.copy(sownAt = null) }.map { if (it.bed != null) it.copy(sownAt = 100) else it }), 100)))
        assertEquals(v3, Save.fromJson(v3.toJson()))
        // 0.4 → 0.5: school came in, the first words went out
        fun paid(n: Int) = Save.fromJson("""{"version":3,"tutorial":$n,"tutorialPaid":$n}""")!!.let { assertEquals(0, it.tutorial); it.tutorialPaid }
        assertEquals(listOf(0, 1, 6, 6, 8), listOf(1, 2, 7, 8, 9).map(::paid))
        assertEquals("0.8 → 0.8.1", listOf(0, 0, 1, 1, 2, 8, 8, 9, 10), listOf(0, 1, 2, 3, 4, 9, 10, 11, 12).map { Save.fromJson("""{"version":5,"tutorialPaid":$it}""")!!.tutorialPaid })
        assertEquals(Tutorial.OVER, Save.fromJson("""{"version":1,"tutorial":100,"tutorialPaid":9}""")!!.tutorial)
    }
}
