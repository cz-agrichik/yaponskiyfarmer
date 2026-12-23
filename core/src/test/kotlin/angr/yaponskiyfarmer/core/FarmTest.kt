package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.FarmScene
import angr.yaponskiyfarmer.core.art.Home
import angr.yaponskiyfarmer.core.art.Iso
import angr.yaponskiyfarmer.core.art.View
import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FarmTest {
    private val first = Save().plots.indexOfFirst { it.open }

    @Test fun field() {
        assertEquals(36, Save().plots.size)
        assertEquals(4, (0 until 36).count { Field.isHouse(it) })
        assertEquals(4, Save().plots.count { it.open })
        assertTrue(Save().plots.indices.none { Field.isHouse(it) && Save().plots[it].open })
    }

    @Test fun riceGrows() {
        val s = Farm.sow(Save(), first, 1000)!!
        assertNull("sown already", Farm.sow(s, first, 1000))
        assertNull("not ripe", Farm.harvest(s, first, 1000 + Crop.RICE.growMs - 1))
        val h = Farm.harvest(s, first, 1000 + Crop.RICE.growMs)!!
        assertEquals(Crop.RICE.harvest, h.has(Crop.RICE))
        assertEquals(Crop.RICE.harvest, h.grown[Crop.RICE])
        assertEquals("the phone's clock went back", Look.GROWING, Farm.look(s, first, 0))
    }

    /** The land and what is built on it are two things. */
    @Test fun landAndBeds() {
        val wild = Save().plots.indices.first { !Save().plots[it].open && !Field.isHouse(it) }
        assertNull(Farm.landWithKoto(Save(), wild))
        assertNull("the house is not for sale", Farm.landWithKoto(Save(koto = 999), 0))
        val s = Farm.landWithKoto(Save(koto = 10, coins = 25), wild)!!
        assertEquals(10 - Balance.landKoto(0), s.koto); assertEquals(1, s.bought)
        assertEquals("only the land", Look.BARE, Farm.look(s, wild, 0)); assertNull(Farm.sow(s, wild, 0))
        assertNotNull(Farm.landWithCoins(Save(coins = 100), wild))
        assertNull("no land — no paddy", Farm.build(Save(coins = 99), wild, Crop.RICE))
        assertNull("not known yet", Farm.build(s.copy(coins = 999), wild, Crop.DAIKON))
        val b = Farm.build(s, wild, Crop.RICE)!!
        assertEquals(25 - Crop.RICE.bed, b.coins); assertEquals(Look.EMPTY, Farm.look(b, wild, 0)); assertNull("built already", Farm.build(b.copy(coins = 99), wild, Crop.RICE))
        val sold = Farm.sellBed(Farm.sow(b, wild, 0)!!, wild)!!
        assertEquals("the land stays", Look.BARE, Farm.look(sold, wild, 0)); assertEquals(1, sold.bought); assertEquals(b.coins + Balance.bedBack(Crop.RICE), sold.coins)
        assertNotNull("another crop on the same land", Farm.build(sold.copy(missions = 1, coins = 99), wild, Crop.DAIKON))
        // one bed always stays: with no beds and no coins there would be no way on
        var all = Save(); for (i in all.plots.indices) Farm.sellBed(all, i)?.let { all = it }
        assertEquals(1, all.plots.count { it.bed != null })
    }

    /** A tap on the house — on its walls and the roof, too — looks inside; the fields around it are still the fields. */
    @Test fun house() {
        for ((u, v, up) in listOf(Triple(1f, 1f, 0f), Triple(1f, 1.8f, 30f), Triple(1.8f, 1f, 30f), Triple(1f, 1f, 80f), Triple(.2f, 1.9f, 40f))) {
            val x = Iso.x(u, v); val y = Iso.y(u, v, up)
            val i = FarmScene.squareAt(x, y)
            assertTrue("$u $v $up", if (i == null) FarmScene.isHouse(x, y) else Field.isHouse(i.first, i.second))
            assertFalse(FarmScene.isSchool(x, y))
        }
        for ((u, v) in listOf(2.5f to .5f, .5f to 2.5f, 2.5f to 2.5f)) assertEquals(u.toInt() to v.toInt(), FarmScene.squareAt(Iso.x(u, v), Iso.y(u, v)))
        assertFalse("the road", FarmScene.isHouse(0f, -95f)); assertFalse("the yard", FarmScene.isHouse(-120f, 60f))
        val all = View(-9e3f, -9e3f, 9e3f, 9e3f)
        fun has(open: Float) = FarmScene.build(Save(), 0, 0f, all, open = open).map { it.sprite }.let { (Art.house in it) to (Home.rooms in it) }
        assertEquals(true to false, has(0f)); assertEquals(true to true, has(.5f)); assertEquals(false to true, has(1f))
    }

    @Test fun orders() {
        var s = Orders.fill(Save())
        assertEquals(Balance.ORDERS, s.orders.size)
        assertEquals("the first one is the first harvest", mapOf(Crop.RICE to Balance.START_PLOTS * Crop.RICE.harvest), s.orders[0].goods)
        assertTrue("enough for a paddy", s.orders[0].coins >= Crop.RICE.bed)
        assertNull(Orders.deliver(s, 0, 0))
        s = Orders.deliver(s.copy(stock = mapOf(Crop.RICE to 13)), 0, 0)!!
        assertEquals(1, s.has(Crop.RICE)); assertEquals(Balance.FIRST_ORDER_COINS, s.coins); assertEquals(1, s.deliveries); assertEquals(Balance.ORDERS, s.orders.size)
        val r = Orders.refuse(s, 1, 100)!!
        assertEquals(100 + Balance.ORDER_WAIT_MS, r.orders[1].from)
        assertNull("not here yet", Orders.refuse(r, 1, 200)); assertNull(Orders.deliver(r.copy(stock = mapOf(Crop.RICE to 999)), 1, 200)); assertNotNull(Orders.deliver(r.copy(stock = mapOf(Crop.RICE to 999)), 1, 100 + Balance.ORDER_WAIT_MS))
        // what is asked can be grown, and is worth it; nobody asks twice at once
        val plots = Save().plots.mapIndexed { i, p -> if (Field.isHouse(i)) p else Plot(true, null, Crop.entries[i % 3]) }
        var big = Orders.fill(Save(plots = plots, ordersMade = 5, missions = 2))
        val mixed = HashSet<Int>()
        repeat(300) {
            for (o in big.orders) {
                assertTrue(o.goods.isNotEmpty() && o.goods.all { (c, n) -> n in c.harvest..60 && big.beds(c) > 0 })
                val plain = o.goods.entries.sumOf { (c, n) -> n * c.price }
                assertTrue("${o.coins} for $plain", o.coins >= plain && o.coins <= plain * 1.5 + 3)
                mixed += o.goods.size
            }
            assertEquals(Balance.ORDERS, big.orders.map { it.who }.toSet().size)
            big = Orders.deliver(big.copy(stock = Crop.entries.associateWith { 99 }), it % 3, 0)!!
        }
        assertEquals(setOf(1, 2), mixed)
    }

    @Test fun missions() {
        assertEquals(50, Missions.now(Save())!!.amount); assertEquals(Crop.RICE, Missions.now(Save())!!.crop)
        assertNull(Missions.take(Save(grown = mapOf(Crop.RICE to 49))))
        val s = Missions.take(Save(grown = mapOf(Crop.RICE to 51)))!!     // the barn is empty: growing counts, not keeping
        assertEquals(listOf(Crop.RICE, Crop.DAIKON), Farm.known(s)); assertEquals(Missions.all[0].coins, s.coins); assertEquals(Crop.DAIKON, Missions.now(s)!!.crop)
        assertEquals("every mission can be done with what is known by then", true, Missions.all.withIndex().all { (i, m) -> m.crop in Farm.known(Save(missions = i)) })
        assertEquals("every crop can be opened", Crop.entries.toSet(), Farm.known(Save(missions = Missions.all.size)).toSet())
        assertNull(Missions.now(Save(missions = Missions.all.size))); assertFalse(Missions.done(Save(missions = Missions.all.size)))
    }

    @Test fun rain() {
        assertNull("nothing grows", Farm.rain(Save(koto = 50), 0))
        val s = Farm.sow(Save(koto = 50), first, 0)!!
        val r = Farm.rain(s, 0)!!
        assertEquals(Crop.RICE.growMs - Balance.RAIN_MS, Farm.msLeft(r.plots[first], 0))
    }

    @Test fun saves() {
        val s = Orders.fill(Farm.sow(Save(stock = mapOf(Crop.RICE to 3), koto = 7, words = mapOf("mizu" to WordState(2, 5))), first, 9)!!)
        assertEquals(s, Save.fromJson(s.toJson()))
        assertNull(Save.fromJson("oops"))
        assertEquals("an old save, a field from the future", 5, Save.fromJson("""{"coins":5,"later":true}""")!!.coins)
    }

    /** Starting over: the farm alone, or the farm and the Japanese. Every field of the save has to be on one of the lists. */
    @Test fun startingOver() {
        val farm = setOf("version", "plots", "rice", "coins", "koto", "harvests", "rains", "sold", "tutorial", "tutorialPaid", "helpSeen", "stock", "grown", "orders", "ordersMade", "deliveries", "missions")
        val japanese = setOf("words", "off", "wanted", "read", "script", "signs", "lessons", "plan", "rounds", "last", "kanji")
        val person = setOf("name", "language")   // who plays: stays whatever is begun again
        fun fields(s: Save) = kotlinx.serialization.json.Json.parseToJsonElement(s.toJson()).let { it as kotlinx.serialization.json.JsonObject }
        assertEquals("a new field in Save: does it belong to the farm or to the Japanese? See Save.newGame", farm + japanese + person, fields(Save()).keys)
        val s = Orders.fill(Save(plots = Save().plots.map { it.copy(open = true) }, coins = 5, koto = 6, harvests = 7, words = mapOf("mizu" to WordState(2, 5)), rains = 1, tutorial = Tutorial.OVER, tutorialPaid = 9, helpSeen = true, off = setOf("food"), wanted = listOf("neko"), read = setOf("house"), script = "KANA",
            signs = mapOf("あ" to WordState(3, 4)), stock = mapOf(Crop.RICE to 9), grown = mapOf(Crop.RICE to 99), deliveries = 3, missions = 1, lessons = setOf("syllables"), plan = mapOf(angr.yaponskiyfarmer.core.learn.Strand.WORDS to angr.yaponskiyfarmer.core.learn.Pace.MORE), rounds = 12, last = angr.yaponskiyfarmer.core.learn.Strand.WORDS, name = "Аня", kanji = mapOf("山" to WordState(2, 7))))
        val before = fields(s); val after = fields(s.newGame()); val new = fields(Save())
        for (f in farm) assertEquals(f, new[f], after[f])
        for (f in japanese) { assertEquals(f, before[f], after[f]); assertNotEquals("$f: nothing to see", new[f], after[f]) }
        for (f in person) assertEquals(f, before[f], after[f])
        val nothing = fields(s.wiped())
        for (f in farm + japanese) assertEquals("$f is erased", new[f], nothing[f])
        for (f in person) assertEquals("$f stays", before[f], nothing[f])
        assertEquals("the story from the beginning", Tutorial.NEW, s.newGame().tutorial); assertEquals(s, Save.fromJson(s.toJson()))
    }

    /** How long the whole field takes: with cards and without. Prints the numbers — for tuning Balance. */
    @Test fun pace() {
        fun run(learn: Boolean): Pair<Int, List<String>> {
            var s = Orders.fill(Save())
            val log = ArrayList<String>()
            val rnd = Random(5)
            var min = 0
            while (s.plots.count { it.bed != null } < 32 || s.missions < Missions.all.size) {
                val now = min * 60_000L
                for (i in s.plots.indices) { Farm.harvest(s, i, now)?.let { s = it }; Farm.sow(s, i, now)?.let { s = it } }
                while (true) { val n = s.orders.indices.firstOrNull { Orders.ready(s, s.orders[it], now) } ?: break; s = Orders.deliver(s, n, now)!! }
                Missions.take(s)?.let { s = it; log += "миссия ${s.missions} — $min мин" }
                if (learn && min % 6 == 0) {   // a round takes about two minutes; one round in six minutes
                    val r = Round(Words.n5, s.words, now, rnd)
                    while (r.card != null) { if (r.card !is Card.Intro) r.answer(rnd.nextInt(8) > 0, now); r.next() }
                    s = s.copy(koto = s.koto + r.earned, words = r.progress)
                }
                while (true) {
                    val want = Missions.now(s)?.crop ?: Crop.entries.minBy { s.beds(it) }
                    val bare = s.plots.indices.firstOrNull { Farm.look(s, it, now) == Look.BARE }
                    if (bare != null) { s = Farm.build(s, bare, want) ?: break; continue }
                    val i = s.plots.indices.firstOrNull { Farm.look(s, it, now) == Look.CLOSED }
                    if (i == null) {   // all is taken: change a paddy for what the mission wants
                        if (Missions.now(s) == null || s.beds(want) >= 5 || s.coins < want.bed) break
                        s = Farm.sellBed(s, s.plots.indices.first { s.plots[it].bed != null && s.plots[it].bed != want })!!; continue
                    }
                    s = (Farm.landWithKoto(s, i) ?: Farm.landWithCoins(s, i)) ?: break
                    if (s.bought % 7 == 0) log += "${s.bought} — $min мин"
                }
                min += 1
                assertTrue("never ends", min < 100_000)
            }
            return min to log
        }
        val with = run(true); val without = run(false)
        println("Всё поле: с карточками ${with.first} мин ${with.second}, без карточек ${without.first} мин ${without.second}")
        assertTrue(with.first < without.first)
    }
}
