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
        val s = Farm.grow(Save(), 1000)
        assertEquals("the first squares are sown before the player comes", 4, Farm.growing(s, 1000)); assertSame("nothing to plant", s, Farm.grow(s, 2000))
        assertNull("not ripe", Farm.harvest(s, first, 1000 + Crop.RICE.growMs - 1))
        val h = Farm.harvest(s, first, 1000 + Crop.RICE.growMs)!!
        assertEquals(Crop.RICE.harvest, h.has(Crop.RICE))
        assertEquals(Crop.RICE.harvest, h.grown[Crop.RICE])
        assertEquals("nothing grows by itself", Look.BARE, Farm.look(Farm.grow(h, 1_000_000), first, 2_000_000)); assertNull(Farm.harvest(h, first, 2_000_000))
        assertEquals("the phone's clock went back", Look.GROWING, Farm.look(s, first, 0))
    }

    /** One pays for the land once and for the seeds every time. */
    @Test fun sowing() {
        val wild = Save().plots.indices.first { !Save().plots[it].open && !Field.isHouse(it) }
        assertNull(Farm.landWithKoto(Save(), wild))
        assertNull("the house is not for sale", Farm.landWithKoto(Save(koto = 999), 0))
        val s = Farm.landWithKoto(Save(koto = 50, coins = 25), wild)!!
        assertEquals(50 - Balance.landKoto(0), s.koto); assertEquals(1, s.bought)
        assertEquals("only the land", Look.BARE, Farm.look(s, wild, 0)); assertNotNull(Farm.landWithCoins(Save(coins = 100), wild))
        val rice = Seed(Crop.RICE)
        // first bought, then taken out of the bag
        val bagless = s.copy(bag = emptyMap())
        assertNull("nothing in the bag", Farm.sow(bagless, wild, rice, 0)); assertNull("not known yet", Farm.buySeeds(s, Seed(Crop.DAIKON), 1)); assertNull("coins are short", Farm.buySeeds(bagless, rice, 26))
        val a = Farm.buySeeds(bagless, rice, 5)!!
        assertEquals(25 - 5 * rice.coins, a.coins); assertEquals(5, a.seeds(rice)); assertEquals("buying is not sowing", s.plots, a.plots); assertEquals(listOf(rice), Farm.bag(a))
        assertNull("no land — nowhere to sow", Farm.sow(a, a.plots.indices.first { Farm.look(a, it, 0) == Look.CLOSED }, rice, 0))
        val b = Farm.sow(a, wild, rice, 0)!!
        assertEquals("paid for already", a.coins, b.coins); assertEquals(4, b.seeds(rice)); assertEquals(Look.GROWING, Farm.look(b, wild, 0)); assertNull("taken", Farm.sow(b, wild, rice, 0))
        assertTrue("the last one leaves the bag", Farm.bag(Farm.sow(a.copy(bag = mapOf(rice.key to 1)), wild, rice, 0)!!).isEmpty())
        val d = Farm.clear(b, wild)!!
        assertEquals("dug over, nothing comes back", Look.BARE, Farm.look(d, wild, 0)); assertEquals(b.coins to 4, d.coins to d.seeds(rice)); assertNull(Farm.clear(d, wild))
        // neither coins nor seeds: a handful of rice from grandma, and only then
        val poor = d.copy(coins = 0, bag = emptyMap())
        assertTrue(Farm.poor(poor)); assertEquals(4, Farm.handful(poor)!!.seeds(rice)); assertNull(Farm.handful(d)); assertNull(Farm.handful(poor.copy(bag = mapOf(rice.key to 1)))); assertNull(Farm.handful(poor.copy(coins = 1)))
        // the fine sort: petals, the same time, three times as much
        val fine = Seed(Crop.RICE, true); val rich = d.copy(coins = 9, koto = 9, missions = 3)
        val p = Farm.buySeeds(rich, fine, 2)!!; val f = Farm.sow(p, wild, fine, 0)!!
        assertEquals(9, f.coins); assertEquals(9 - 2 * fine.koto, f.koto); assertEquals("apart from the plain ones", 4 to 1, f.seeds(rice) to f.seeds(fine)); assertNull("petals are short", Farm.buySeeds(rich, fine, 9)); assertNull("no such sort", Farm.buySeeds(rich.copy(koto = 99), Seed(Crop.SOY, true), 1))
        assertEquals(Crop.RICE.harvest * Balance.FINE, Farm.harvest(f, wild, Crop.RICE.growMs)!!.let { assertFalse("the next one is as you sow it", it.plots[wild].fine); it.grown[Crop.RICE] })
        assertEquals(f, Save.fromJson(f.toJson()))
        // grandma sees whether there is something to sow
        assertEquals(Farm.Hint.SOW, Farm.hint(d, 0)); assertEquals(Farm.Hint.SHOP, Farm.hint(poor, 0))
    }

    /** The neighbours: coins and hearts, a heart is worth a coin — and what comes of them stays for good. */
    @Test fun neighbours() {
        assertTrue("nobody before the first order", Orders.fill(Save()).asks.isEmpty())
        var s = Orders.fill(Save(deliveries = 1)); assertEquals(setOf(Neighbour.TANAKA), s.asks.keys)
        assertEquals("one after another", Neighbour.entries.toSet(), Orders.fill(s.copy(missions = 2)).asks.keys)
        val a = s.asks.getValue(Neighbour.TANAKA); val plain = Orders.plain(a.goods)
        assertNull(Neighbours.deliver(s, Neighbour.TANAKA, 0))
        // coins — 30…60 % of the price, coins and hearts together — 100…150 %, each by itself
        val drawn = (1..400).map { k -> Orders.fill(Save(deliveries = 1, asksMade = k)).asks.getValue(Neighbour.TANAKA).let { val x = Orders.plain(it.goods); it.coins / x to (it.coins + it.hearts) / x } }
        assertTrue(drawn.all { (c, all) -> c in .3 - .09..(.6 + .09) && all in 1 - .09..(1.5 + .09) }); assertEquals(.45, drawn.map { it.first }.average(), .02); assertEquals(1.25, drawn.map { it.second }.average(), .02)
        // …and it takes petals: one, and one more for each square
        assertEquals(a.goods.getValue(Crop.RICE) / Crop.RICE.harvest + 1, a.koto); assertFalse("petals are short", Orders.ready(s.copy(stock = mapOf(Crop.RICE to 99), koto = a.koto - 1), a, 1000)); assertTrue((1..200).all { k -> Orders.fill(Save(deliveries = 1, missions = 6, asksMade = k, plots = List(36) { Plot(open = !Field.isHouse(it)) })).asks.values.all { it.koto in 2..Balance.ASK_MOST + 1 } })
        s = Neighbours.deliver(s.copy(stock = mapOf(Crop.RICE to 99), koto = 50), Neighbour.TANAKA, 1000)!!
        assertEquals("the petals are gone", 50 - a.koto, s.koto)
        assertEquals(a.hearts, Neighbours.hearts(s, Neighbour.TANAKA)); assertEquals(a.coins, s.coins)
        val next = s.asks.getValue(Neighbour.TANAKA); assertEquals("not at once", 1000 + Balance.ASK_WAIT_MS, next.from); assertFalse(Orders.ready(s, next, 2000)); assertNull(Neighbours.deliver(s, Neighbour.TANAKA, 2000)); assertTrue(Orders.ready(s, next, next.from))
        assertNull("it hasn't come yet", Neighbours.refuse(s, Neighbour.TANAKA, 2000)); assertEquals("a refusal doesn't hurry it", next.from + Balance.ASK_WAIT_MS, Neighbours.refuse(s, Neighbour.TANAKA, next.from)!!.asks.getValue(Neighbour.TANAKA).from)
        // the levels
        fun with(n: Neighbour, k: Int) = Save(hearts = mapOf(n to Balance.LEVELS[k - 1]), deliveries = 1, missions = 6)
        val almost = Save(hearts = mapOf(Neighbour.TANAKA to Balance.LEVELS[0] - 1)); assertEquals(0, Neighbours.level(almost, Neighbour.TANAKA)); assertEquals(Balance.LEVELS[0], Neighbours.next(almost, Neighbour.TANAKA))
        assertNull(Neighbours.next(with(Neighbour.KENTA, 5), Neighbour.KENTA)); assertEquals(1f, Neighbours.part(with(Neighbour.KENTA, 5), Neighbour.KENTA))
        assertEquals("everything ripens sooner", Crop.TEA.growMs * 3 / 4, Farm.growMs(with(Neighbour.TANAKA, 5), Crop.TEA))
        fun pays(s: Save) = (1..300).map { Orders.fill(s.copy(ordersMade = it * 10, orders = emptyList())).orders.sumOf { o -> o.coins } }.sum().toDouble()
        assertEquals("the orders pay more", 1.25, pays(with(Neighbour.KENTA, 5)) / pays(with(Neighbour.KENTA, 5).copy(hearts = emptyMap())), .01)
        fun waits(s: Save) = Orders.fill(s).let { o -> Orders.refuse(o, 1, 1000)!!.orders[1].from - 1000 }
        assertEquals("the orders come sooner", listOf(100, 85, 25), listOf(waits(Save(deliveries = 1)), waits(with(Neighbour.NATSU, 1)), waits(with(Neighbour.NATSU, 5))).map { (it * 100 / Balance.ORDER_WAIT_MS).toInt() })
        val quick = Orders.fill(with(Neighbour.NATSU, 5).copy(stock = Crop.entries.associateWith { 99 }, koto = 99)); assertEquals("after a delivery too", 1000 + Orders.wait(quick), Orders.deliver(quick, 0, 1000)!!.orders[0].from); assertEquals("but not what she asks for herself", 1000 + Balance.ASK_WAIT_MS, Neighbours.deliver(quick, Neighbour.NATSU, 1000)!!.asks.getValue(Neighbour.NATSU).from)
        assertTrue(Balance.LEVELS.zipWithNext().all { (x, y) -> y - x > x })
    }

    /** The orders from the town: one crop, two or three — 3 : 2 : 1, each kind with a pay of its own, and every crop that is open is as likely as any other. */
    @Test fun kindsOfOrders() {
        fun drawn(missions: Int, plots: Int = 20) = (1..6000).map { k -> Orders.fill(Save(deliveries = 1, missions = missions, ordersMade = k * 3, plots = List(36) { Plot(open = !Field.isHouse(it) && it >= 36 - plots) })).orders.first() }
        assertTrue("only rice", drawn(0).all { it.goods.keys == setOf(Crop.RICE) })
        fun shares(l: List<Order>) = (1..3).map { k -> l.count { it.goods.size == k } / l.size.toDouble() }
        shares(drawn(1)).let { assertEquals(.6, it[0], .02); assertEquals(.4, it[1], .02); assertEquals(0.0, it[2], 0.0) }
        for (l in listOf(drawn(2), drawn(6), drawn(6, plots = 4))) { val x = shares(l); assertEquals(.5, x[0], .02); assertEquals(.333, x[1], .02); assertEquals(.167, x[2], .02) }
        val all = drawn(6)
        for ((k, pays) in listOf(1.0..1.3, 1.3..1.5, 1.5..2.0).withIndex()) { val x = all.filter { it.goods.size == k + 1 && it.coins > 60 }.map { it.coins / Orders.plain(it.goods) }; assertTrue("${k + 1}: ${x.min()}…${x.max()}", x.min() > pays.start - .01 && x.max() < pays.endInclusive + .01); assertEquals((pays.start + pays.endInclusive) / 2, x.average(), .01) }
        val often = Crop.entries.map { c -> all.count { c in it.goods } }; assertTrue("$often", often.all { it.toDouble() in often.average() * .93..often.average() * 1.07 })
        assertTrue("whole squares, none of nothing", all.all { o -> o.goods.all { (c, n) -> n > 0 && n % c.harvest == 0 } })
    }

    /** Small talk: somebody begins and ends it, and it doesn't call the player he or she. */
    @Test fun chats() {
        assertEquals(21, Chats.all.size); assertEquals(Chats.all.size, Chats.all.map { it.id }.toSet().size)
        for (c in Chats.all) {
            assertTrue(c.id, c.lines.size >= 3 && !c.lines.first().mine && !c.lines.last().mine && c.question.length <= 40)
            for (l in c.lines) { assertTrue("${c.id}: ${l.text.length}", l.text.length <= 190); if (l.mine) assertFalse("${c.id}: ${l.text}", Regex("(?i)(^|[ ,])я [а-я]+(л|ла|лся|лась|ен|на)([ .,!?]|$)").containsMatchIn(l.text)) }
            assertTrue(c.after in 0..Balance.LEVELS.size)
        }
        for (w in Neighbour.entries) { assertEquals("two things to ask at once", 2, Chats.open(Save(), w).size); assertTrue(Chats.fresh(Save(), w)) }
        val s = Save(hearts = mapOf(Neighbour.NATSU to Balance.LEVELS[1]), heard = setOf("natsu.hello"))
        assertEquals(4, Chats.open(s, Neighbour.NATSU).size); assertEquals(3, Chats.later(s, Neighbour.NATSU)); assertEquals("what was told once stays", 5, Chats.open(s.copy(heard = setOf("natsu.night")), Neighbour.NATSU).size)
        assertFalse(Chats.fresh(s.copy(heard = Chats.all.map { it.id }.toSet()), Neighbour.NATSU))
    }

    /** Everyone stands where a finger finds them, and nobody stands on a square of the field. */
    @Test fun placesInTheVillage() {
        val scene = angr.yaponskiyfarmer.core.art.FarmScene; val iso = angr.yaponskiyfarmer.core.art.Iso
        for (n in Neighbour.entries) {
            val (u, v) = scene.PLACES.getValue(n); val x = iso.x(u, v); val y = iso.y(u, v)
            for (up in listOf(0, 20, 45, 66)) { assertEquals("$n $up", n, scene.neighbourAt(x, y - up)); if (n != Neighbour.NATSU) assertFalse("$n and the truck", scene.isTruck(x, y - up)); assertFalse(scene.isSchool(x, y - up) || scene.isLibrary(x, y - up) || scene.isHouse(x, y - up)) }
            assertTrue("$n is in sight", x in scene.LEFT..scene.RIGHT && y < scene.BOTTOM)
        }
        // Natsu stands by the truck and drives away with it; whoever aims at the truck itself doesn't get her
        assertTrue(scene.isTruck(200f, 40f)); assertNull(scene.neighbourAt(200f, 40f)); scene.PLACES.getValue(Neighbour.NATSU).let { (u, v) -> assertNull(scene.neighbourAt(iso.x(u, v), iso.y(u, v), parked = false)) }
        for (v in 0 until Field.SIZE) for (u in 0 until Field.SIZE) { val x = iso.x(u + .5f, v + .5f); val y = iso.y(u + .5f, v + .5f); assertNull("$u $v", scene.neighbourAt(x, y)) }
    }

    /** What happens on the farm: it is tapped where it is drawn, and it ends well — or at least it ends. */
    @Test fun troubles() {
        val rnd = Random(4); val s = Farm.grow(Save(deliveries = 1, stock = mapOf(Crop.RICE to 30), coins = 5, plots = Save().plots.mapIndexed { i, p -> if (Field.isHouse(i)) p else Plot(true, 0, Crop.RICE) }), 0)
        assertFalse("nothing to steal", Troubles.can(Save(), TroubleKind.TANUKI)); assertFalse(Troubles.can(Save(), TroubleKind.LAUNDRY)); assertTrue(TroubleKind.entries.all { Troubles.can(s, it) })
        for (k in TroubleKind.entries) repeat(20) {
            var t = Troubles.start(s, k, 1000, rnd); var now = 1000L; var taps = 0
            while (t.overAt == null) {
                now += 300; t = Troubles.step(s, t, now, rnd)
                val spot = angr.yaponskiyfarmer.core.art.TroubleScene.spots(t, now).firstOrNull { t.marks[it.mark].caughtAt == null } ?: continue
                val i = angr.yaponskiyfarmer.core.art.TroubleScene.at(t, spot.x + 9, spot.y - 9, now) ?: continue
                Troubles.tap(s, t, i, now, rnd)?.let { t = it; taps++ }
            }
            assertEquals("$k", t.marks.size, t.caught); assertEquals(if (k == TroubleKind.TANUKI) 3 else t.marks.size, taps); assertTrue("there is time enough", now - 1000 < k.lastsMs * .8)
            assertNull("too late", Troubles.tap(s, t, 0, now, rnd)); assertTrue(angr.yaponskiyfarmer.core.art.TroubleScene.spots(t, now + Troubles.LEAVE_MS).isEmpty())
            val e = Troubles.end(s, t)
            when (k) { TroubleKind.TANUKI -> { assertEquals(30 + t.loot!!.second, e.has(Crop.RICE)); assertEquals("missions count only what was grown", s.grown, e.grown) }; TroubleKind.CROWS -> assertEquals(5 + t.prize, e.coins); TroubleKind.LAUNDRY -> assertEquals(t.prize, Neighbours.hearts(e, Neighbour.TANAKA)) }
            // nobody taps
            var x = Troubles.start(s, k, 1000, rnd); now = 1000; while (x.overAt == null) { now += 500; x = Troubles.step(s, x, now, rnd) }
            assertTrue(now - 1000 in k.lastsMs..k.lastsMs + 500); val lost = Troubles.end(s, x)
            if (k == TroubleKind.TANUKI) assertEquals(30 - x.loot!!.second, lost.has(Crop.RICE)) else assertEquals("nothing is taken", s, lost)
        }
    }

    /** Two prices, each with its own count: +18% in petals, +30% in coins — and only in what the last square was paid with. */
    @Test fun landPrices() {
        assertEquals(listOf(40, 47, 56, 66, 78), (0..4).map(Balance::landKoto)); assertEquals(listOf(40, 52, 68, 88, 114), (0..4).map(Balance::landCoins))
        val wild = Save().plots.indices.filter { !Save().plots[it].open && !Field.isHouse(it) }
        var s = Save(koto = 1000, coins = 1000)
        for (n in 0..2) s = Farm.landWithKoto(s, wild[n])!!
        assertEquals(1000 - 40 - 47 - 56, s.koto); assertEquals(66, s.landKoto); assertEquals("coins are as cheap as at first", 40, s.landCoins)
        s = Farm.landWithCoins(s, wild[3])!!
        assertEquals(960, s.coins); assertEquals(52, s.landCoins); assertEquals("and petals don't mind", 66, s.landKoto); assertEquals(4, s.bought)
        // who paid with what wasn't known before: half and half
        val old = Save.fromJson(s.copy(version = 6, boughtKoto = 0).toJson())!!
        assertEquals(2, old.boughtKoto); assertEquals(56, old.landKoto); assertEquals(68, old.landCoins); assertEquals("not twice", 3, Save.fromJson(s.toJson())!!.boughtKoto)
        assertEquals("a new farm — the first prices", 40, s.newGame().landKoto)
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
        fun has(open: Float) = FarmScene.build(Save(), 0, 0f, all, open = open).map { it.sprite }.let { (Art.house in it) to (Home.rooms() in it) }
        assertEquals(true to false, has(0f)); assertEquals(true to true, has(.5f)); assertEquals(false to true, has(1f))
    }

    @Test fun orders() {
        var s = Orders.fill(Save())
        assertEquals(Balance.ORDERS, s.orders.size)
        assertEquals("the first one is the first harvest", mapOf(Crop.RICE to Balance.START_PLOTS * Crop.RICE.harvest), s.orders[0].goods)
        assertTrue("enough for the seeds", s.orders[0].coins >= 4 * Seed(Crop.RICE).coins)
        assertNull(Orders.deliver(s, 0, 0))
        s = Orders.deliver(s.copy(stock = mapOf(Crop.RICE to 13)), 0, 0)!!
        assertEquals(1, s.has(Crop.RICE)); assertEquals(Balance.FIRST_ORDER_COINS, s.coins); assertEquals(1, s.deliveries); assertEquals(Balance.ORDERS, s.orders.size)
        assertEquals("the next one takes its time", Balance.ORDER_WAIT_MS, s.orders[0].from)
        val r = Orders.refuse(s, 1, 100)!!
        assertEquals(100 + Balance.ORDER_WAIT_MS, r.orders[1].from)
        assertNull("not here yet", Orders.refuse(r, 1, 200)); assertNull(Orders.deliver(r.copy(stock = mapOf(Crop.RICE to 999)), 1, 200)); assertNotNull(Orders.deliver(r.copy(stock = mapOf(Crop.RICE to 999)), 1, 100 + Balance.ORDER_WAIT_MS))
        // what is asked can be grown, and is worth it; nobody asks twice at once
        val plots = Save().plots.mapIndexed { i, p -> if (Field.isHouse(i)) p else Plot(true) }
        var big = Orders.fill(Save(plots = plots, ordersMade = 5, missions = Missions.all.size))
        val mixed = HashSet<Int>()
        repeat(300) {
            for (o in big.orders) {
                assertTrue(o.goods.isNotEmpty() && o.goods.all { (c, n) -> n % c.harvest == 0 && n / c.harvest in 1..Balance.ORDER_MOST })
                val plain = o.goods.entries.sumOf { (c, n) -> n * c.price }
                val pays = Balance.ORDER_KINDS[o.goods.size - 1].pays; assertTrue("${o.coins} for $plain", o.coins >= plain * pays.first / 100 - .5 && o.coins <= plain * pays.last / 100 + .5)
                mixed += o.goods.size
            }
            assertEquals(Balance.ORDERS, big.orders.map { it.who }.toSet().size)
            big = Orders.deliver(big.copy(stock = Crop.entries.associateWith { 999 }), it % 3, (it + 1) * 3_600_000L)!!
        }
        assertEquals(setOf(1, 2, 3), mixed)
        assertEquals("only what is known", setOf(Crop.RICE), (1..50).flatMap { Orders.fill(Save(deliveries = 1, ordersMade = it)).orders.flatMap { o -> o.goods.keys } }.toSet())
        val need = Save(orders = listOf(Order(Customer.INN, mapOf(Crop.RICE to 9), 1)), stock = mapOf(Crop.RICE to 2), plots = Save().plots.mapIndexed { i, p -> if (i == first) Plot(true, 0, Crop.RICE) else p.copy(bed = null) })
        assertEquals("what is worth sowing: over the barn and the field", 9 - 2 - 3, Orders.lacks(need, Crop.RICE, 0))
    }

    /** The curve of the prices: a minute of rice, and every next crop is worth 15% more a minute. */
    @Test fun prices() {
        assertEquals("rice as it always was", 2.0, Crop.RICE.price, 1e-9)
        for ((a, b) in Crop.entries.zipWithNext()) { assertEquals("$b after $a", 1.15, b.minute / a.minute, 1e-9); assertTrue(b.growMs > a.growMs) }
        assertTrue("the first order is worth it, too", Balance.FIRST_ORDER_COINS / (Balance.FIRST_ORDER * Crop.RICE.price) in 1.0..1.5)
        println("Цены: " + Crop.entries.joinToString { "%s — минута %.2f, урожай за %d мин %.1f, штука %.2f, семена %d".format(it, it.minute, it.growMs / 60_000, it.worth, it.price, Seed(it).coins) })
        for (c in Crop.entries) assertTrue("seeds are a small part of the harvest", Seed(c).coins in 1..(c.worth * .22).toInt().coerceAtLeast(1))
    }

    /** What the family gets for petals: the way to a new crop goes through it, and there is no other way. */
    @Test fun treats() {
        assertEquals("the first one asks only for rice, then the house, the daughter, dad and grandma; the last one is free again", listOf(null, Treat.TATAMI, Treat.UNIFORM, Treat.WORKWEAR, Treat.KIMONO, null), Missions.all.map { it.treat })
        assertTrue(Treats.styles.let { l -> l.size == 12 && l.map { it.id }.toSet().size == 12 })
        for (t in Treat.entries) { val p = Treats.page(t); assertEquals(3, p.styles.size); for (x in p.styles) { assertTrue("${x.id}: ${x.about.length}", x.about.length <= 110); assertTrue(x.name.length <= 16 && x.ja.kana.isNotEmpty()); assertFalse(x.ja.kiriji.isBlank()) }; assertTrue(p.why.length <= 160 && p.thanks.length <= 130) }
        assertEquals(listOf("хэрицукидатами", "рю:кю:татами", "васитатами"), Treats.page(Treat.TATAMI).styles.map { it.ja.kiriji })
        // all of them can be drawn, each in its own way
        assertEquals(4, (listOf(null) + Treats.page(Treat.TATAMI).styles.map { it.id }).map { Home.rooms(it) }.toSet().size); assertSame(Home.rooms("washi"), Home.rooms("washi"))
        for (p in angr.yaponskiyfarmer.core.art.Person.entries) for (x in p.treat?.let { Treats.page(it).styles }.orEmpty()) { val o = angr.yaponskiyfarmer.core.art.People; assertNotSame(o.portrait(p, true), o.portrait(p, true, x.id)); assertTrue(o.dressed(p, x.id).box[3] > 150); assertNotSame(o.figure(p), o.figure(p, x.id)) }
        val (edged, ryukyu) = Treats.page(Treat.TATAMI).styles; val sailor = Treats.page(Treat.UNIFORM).styles[0]
        assertNull("not yet", Treats.buy(Save(koto = 999), edged))
        val s = Save(koto = 50, missions = 1, grown = mapOf(Crop.DAIKON to 80))
        assertTrue(Missions.full(s)); assertFalse("daikon alone isn't enough", Missions.done(s)); assertNull(Missions.take(s)); assertNull("petals are short", Treats.buy(s.copy(koto = 39), edged)); assertNull("not hers yet", Treats.buy(s, sailor))
        val b = Treats.buy(s, ryukyu)!!
        assertEquals(50 - Treat.TATAMI.koto, b.koto); assertEquals(ryukyu, Treats.chosen(b, Treat.TATAMI)); assertNull("once", Treats.buy(b.copy(koto = 99), edged)); assertEquals(b, Save.fromJson(b.toJson()))
        assertEquals(2, Missions.take(b)!!.missions); assertFalse("the mats alone aren't enough either", Missions.done(b.copy(grown = emptyMap())))
        // grandma: first the field, then what is missing
        val idle = Farm.grow(s.copy(signs = mapOf("い" to WordState(2)), deliveries = 1), 0)
        assertEquals(Farm.Hint.TREAT, Farm.hint(idle, 0)); assertEquals(Farm.Hint.SAVE, Farm.hint(idle.copy(koto = 39), 0)); assertEquals(Farm.Hint.MISSION, Farm.hint(idle.copy(treats = b.treats), 0))
        // an old save, some missions further: what was missed is still wanted; when all the missions are over it may be bought, too
        val old = Save.fromJson("""{"version":14,"tutorial":100,"missions":3,"koto":300,"asks":{"TANAKA":{"goods":{"RICE":3},"coins":2,"hearts":4}}}""")!!
        assertEquals(listOf(Treat.TATAMI, Treat.UNIFORM, Treat.WORKWEAR), Treats.due(old)); assertEquals("asked before — no petals", 0, old.asks.getValue(Neighbour.TANAKA).koto); assertEquals(Treat.entries.toList(), Treats.due(Save(missions = 6))); assertNotNull(Treats.buy(Save(missions = 6, koto = 99), sailor))
    }

    @Test fun missions() {
        assertEquals(50, Missions.now(Save())!!.amount); assertEquals(Crop.RICE, Missions.now(Save())!!.crop)
        assertNull(Missions.take(Save(grown = mapOf(Crop.RICE to 49))))
        val s = Missions.take(Save(grown = mapOf(Crop.RICE to 51)))!!     // the barn is empty: growing counts, not keeping
        assertEquals(listOf(Crop.RICE, Crop.DAIKON), Farm.known(s)); assertEquals("a new crop is all there is", Save().coins, s.coins); assertEquals(Crop.DAIKON, Missions.now(s)!!.crop)
        assertEquals("every mission can be done with what is known by then", true, Missions.all.withIndex().all { (i, m) -> m.crop in Farm.known(Save(missions = i)) })
        assertEquals("every crop can be opened", Crop.entries.toSet(), Farm.known(Save(missions = Missions.all.size)).toSet())
        assertNull(Missions.now(Save(missions = Missions.all.size))); assertFalse(Missions.done(Save(missions = Missions.all.size)))
    }

    @Test fun rain() {
        assertNull("all is ripe", Farm.rain(Farm.grow(Save(koto = 50), 0), 10 * Crop.RICE.growMs))
        val s = Farm.grow(Save(koto = 50), 0)
        val r = Farm.rain(s, 0)!!
        assertEquals("rice is ripe at once", Look.RIPE, Farm.look(r, first, 0)); assertEquals(50 - Balance.RAIN_KOTO, r.koto)
        // the next one — in a minute; what grows longer isn't ripe yet
        val berries = s.copy(plots = s.plots.mapIndexed { i, p -> if (i == first) p.copy(bed = Crop.STRAWBERRY, sownAt = 100_000) else p })
        val one = Farm.rain(berries, 100_000)!!
        assertEquals(Crop.STRAWBERRY.growMs - Balance.RAIN_MS, Farm.msLeft(one, one.plots[first], 100_000))
        assertNull("the cloud isn't back", Farm.rain(one, 159_000)); assertEquals(1_000, Farm.rainWait(one, 159_000)); assertEquals(2, Farm.rain(one, 160_000)!!.rains)
        assertNotNull("the clock was put back", Farm.rain(one, 50_000))
    }

    @Test fun saves() {
        val s = Orders.fill(Farm.grow(Save(stock = mapOf(Crop.RICE to 3), koto = 7, words = mapOf("mizu" to WordState(2, 5))), 9))
        assertEquals(s, Save.fromJson(s.toJson()))
        assertNull(Save.fromJson("oops"))
        val wo = Save(version = 10, signs = mapOf("を" to WordState(3), "い" to WordState(2)))
        assertEquals("を goes away until its lesson", setOf("い"), Save.fromJson(wo.toJson())!!.signs.keys); assertEquals("but not when it is learnt", 2, Save.fromJson(wo.copy(signs = wo.signs + ("を" to WordState(4))).toJson())!!.signs.size)
        // 0.10: the beds were bought, two crops had other names, two customers were no neighbours yet
        val beds = Save.fromJson("""{"version":11,"coins":7,"tutorial":100,"missions":4,"stock":{"EGGPLANT":5,"RICE":1},"orders":[{"who":"TEMPLE","goods":{"CORN":5},"coins":9}],"plots":[""" + (0 until 36).joinToString(",") { """{"open":${it > 13},"bed":${if (it in 14..18) "\"RICE\"" else if (it == 19) "\"CORN\"" else "null"},"sownAt":5}""" } + "]}")!!
        assertEquals("the coins spent on the beds come back, the first four were the family's", 7 + 20 + 210, beds.coins); assertEquals(5, beds.has(Crop.SOY)); assertEquals(Crop.WASABI, beds.plots[19].bed); assertEquals(5L, beds.plots[19].sownAt); assertTrue(beds.orders.isEmpty()); assertEquals("once only", beds, Save.fromJson(beds.toJson()))
        // 0.11: the trust became hearts, the wishes are priced anew, the seeds are in a bag
        val trust = Save.fromJson("""{"version":12,"coins":7,"tutorial":100,"tutorialPaid":9,"deliveries":5,"hand":{"crop":"RICE","fine":true},"trust":{"TANAKA":210,"KENTA":30,"MORI":9000},"asks":{"TANAKA":{"goods":{"RICE":3},"coins":2,"trust":4}}}""")!!
        assertEquals("nobody goes down a level", listOf(2, 0, 5), Neighbour.entries.map { Neighbours.level(trust, it) }); assertEquals("the priest's hearts are Natsu's now", 9000, Neighbours.hearts(trust, Neighbour.NATSU)); assertEquals(30, Neighbours.hearts(trust, Neighbour.KENTA)); assertTrue(trust.asks.isEmpty()); assertEquals(10, trust.tutorialPaid); assertEquals(4, trust.seeds(Seed(Crop.RICE))); assertEquals(trust, Save.fromJson(trust.toJson()))
        // 0.12: the priest gave his place to Natsu, with the hearts and with what he asked for
        val priest = Save.fromJson("""{"version":13,"name":"MORI","tutorial":100,"deliveries":5,"missions":2,"hearts":{"TANAKA":60,"MORI":300},"heard":["mori.hat"],"asks":{"MORI":{"goods":{"RICE":3},"coins":2,"hearts":4}}}""")!!
        assertEquals(listOf(1, 0, 2), Neighbour.entries.map { Neighbours.level(priest, it) }); assertEquals(4, priest.asks.getValue(Neighbour.NATSU).hearts); assertEquals("MORI", priest.name); assertEquals(priest, Save.fromJson(priest.toJson()))
        assertEquals("an old save, a field from the future", 5, Save.fromJson("""{"coins":5,"later":true}""")!!.coins)
    }

    /** Starting over: the farm alone, or the farm and the Japanese. Every field of the save has to be on one of the lists. */
    @Test fun startingOver() {
        val farm = setOf("version", "plots", "rice", "coins", "koto", "harvests", "rains", "rainedAt", "sold", "tutorial", "tutorialPaid", "helpSeen", "stock", "grown", "orders", "ordersMade", "deliveries", "missions", "boughtKoto", "asks", "asksMade", "hearts", "bag", "heard", "treats")
        val japanese = setOf("words", "off", "wanted", "read", "script", "signs", "lessons", "plan", "rounds", "lessonAt", "kanji", "patterns", "seed", "cards", "letters", "aloud", "met")
        val person = setOf("name", "language")   // who plays: stays whatever is begun again
        fun fields(s: Save) = kotlinx.serialization.json.Json.parseToJsonElement(s.toJson()).let { it as kotlinx.serialization.json.JsonObject }
        assertEquals("a new field in Save: does it belong to the farm or to the Japanese? See Save.newGame", farm + japanese + person, fields(Save()).keys)
        val s = Orders.fill(Save(plots = Save().plots.map { it.copy(open = true) }, coins = 5, koto = 6, harvests = 7, words = mapOf("mizu" to WordState(2, 5)), rains = 1, tutorial = Tutorial.OVER, tutorialPaid = 9, helpSeen = true, off = setOf("food"), wanted = listOf("neko"), read = setOf("house"), script = "KANA",
            signs = mapOf("あ" to WordState(3, 4)), stock = mapOf(Crop.RICE to 9), grown = mapOf(Crop.RICE to 99), deliveries = 3, missions = 1, boughtKoto = 4, asks = mapOf(Neighbour.TANAKA to Ask(mapOf(Crop.RICE to 3), 2, 4)), asksMade = 3, hearts = mapOf(Neighbour.TANAKA to 9), bag = mapOf("TEA" to 3), treats = mapOf(Treat.TATAMI to "washi"), heard = setOf("mori.hat"), lessons = setOf("syllables"), plan = mapOf(angr.yaponskiyfarmer.core.learn.Strand.WORDS to angr.yaponskiyfarmer.core.learn.Pace.MORE), rounds = 12, lessonAt = 7, name = "Аня", kanji = mapOf("山" to WordState(2, 7)), patterns = mapOf("it-is" to WordState(2, 8)), seed = 77, cards = 20, letters = 8, aloud = false, met = true))
        val before = fields(s); val after = fields(s.newGame()); val new = fields(Save())
        for (f in farm) assertEquals(f, new[f], after[f])
        for (f in japanese) { assertEquals(f, before[f], after[f]); assertNotEquals("$f: nothing to see", new[f], after[f]) }
        for (f in person) assertEquals(f, before[f], after[f])
        val nothing = fields(s.wiped())
        for (f in farm + japanese) assertEquals("$f is erased", new[f], nothing[f])
        for (f in person) assertEquals("$f stays", before[f], nothing[f])
        assertEquals("the story from the beginning", Tutorial.NEW, s.newGame().tutorial); assertEquals(s, Save.fromJson(s.toJson()))
    }

    /** Petals instead of waiting: a petal a minute, and nothing else changes. */
    @Test fun hurry() {
        val now = 1_000_000L; val s = Orders.fill(Farm.grow(Save(tutorial = Tutorial.OVER), now).copy(koto = 30))
        val i = s.plots.indexOfFirst { it.bed == Crop.RICE }; assertEquals(3, Balance.hurryKoto(Farm.msLeft(s, s.plots[i], now))); assertEquals("a minute begun counts", 2, Balance.hurryKoto(60_001)); assertEquals(0, Balance.hurryKoto(0))
        val x = Farm.hurry(s, i, now)!!; assertEquals(Look.RIPE, Farm.look(x, i, now)); assertEquals(27, x.koto); assertEquals("only this one", s.plots.filterIndexed { k, _ -> k != i }, x.plots.filterIndexed { k, _ -> k != i })
        assertNull("ripe already", Farm.hurry(x, i, now)); assertNull("not enough", Farm.hurry(s.copy(koto = 2), i, now)); assertNull("nothing grows there", Farm.hurry(s, s.plots.indexOfFirst { !it.open }, now))
        val gone = Orders.refuse(s, 1, now)!!; val o = gone.orders[1]; assertTrue(o.from > now); assertNull("it is here", Orders.call(gone, 0, now)); assertNull(Orders.call(gone.copy(koto = 0), 1, now))
        val came = Orders.call(gone, 1, now)!!; assertEquals(now, came.orders[1].from); assertEquals("the same order, only sooner", o.goods, came.orders[1].goods); assertEquals(gone.koto - Balance.callKoto(o.from - now), came.koto)
        val t = Orders.fill(s.copy(deliveries = 1)); val ask = Neighbours.refuse(t, Neighbour.TANAKA, now)!!; assertNull(Neighbours.call(t, Neighbour.TANAKA, now)); val asked = Neighbours.call(ask, Neighbour.TANAKA, now + 60_000)!!
        assertEquals(now + 60_000, asked.asks.getValue(Neighbour.TANAKA).from); assertEquals(t.koto - (Balance.ASK_WAIT_MS / 60_000 - 1).toInt() * Balance.CALL_KOTO, asked.koto); assertNull("she doesn't ask yet", Neighbours.call(ask, Neighbour.NATSU, now))
    }

    /** Sentences were a part of grammar before: whoever had it switched off gets no patterns either. */
    @Test fun patternsCameIntoOldSaves() {
        fun old(s: Save) = Save.fromJson(s.toJson().replace("\"version\":${Save.VERSION}", "\"version\":15"))!!
        val g = angr.yaponskiyfarmer.core.learn.Strand.GRAMMAR; val p = angr.yaponskiyfarmer.core.learn.Strand.PATTERNS; val off = angr.yaponskiyfarmer.core.learn.Pace.OFF
        assertFalse(old(Save(plan = mapOf(g to off))).learns(p)); assertTrue(old(Save()).learns(p)); assertEquals(Save.VERSION, old(Save()).version)
        assertNotNull("the sentences learnt before are forgotten, the rest stays", Save.fromJson("""{"version":15,"phrases":{"水です":{"level":4,"due":0}},"words":{"mizu":{"level":4,"due":0}}}""")!!.words["mizu"])
    }

    /** The prices hold by the balancer's words: what it says in docs/balance-report.md has to stay true. */
    @Test fun balance() {
        val plain = Balancer.Games(Balancer.PLAIN); val wise = Balancer.Games(Balancer.MAIN); val greedy = Balancer.Games(Balancer.GREEDY); val alone = Balancer.play(Balancer.NONE)
        println("Вся игра: без карточек ${Balancer.time(alone.end)}, без сорта ${Balancer.time(plain.end)}, с расчётом ${Balancer.time(wise.end)}, всё в семена ${Balancer.time(greedy.end)}")
        assertNull("without the cards there is no way beyond the second crop", alone.all); assertEquals(1, alone.missions.size)
        assertTrue("the fine sort helps at first", wise.earned(60) > plain.earned(60) * 1.04); assertTrue("but it isn't the only way", wise.earned(60) < plain.earned(60) * 1.6)
        assertTrue("…and no trap for whoever spends everything on it", greedy.end!! < plain.end!! * 1.6)
        val steps = Missions.all.indices.map { wise.mission(it)!! }.let { m -> m.mapIndexed { i, x -> x - if (i == 0) 0 else m[i - 1] } }
        println("Миссии, минут каждая: $steps"); assertTrue("each new crop takes a little longer than the one before, or as long — the draw of the cards moves it by some minutes: $steps", steps.drop(1).zipWithNext().all { (a, b) -> b > a * .92 } && steps.last() > steps[1] * 3)
        val friend = Balancer.play(Balancer.MAIN, 180); println("Дружба за три часа: ${Neighbour.entries.map { Neighbours.level(friend.at(180).s, it) }}"); assertTrue("friendship can't be hurried", Neighbour.entries.all { Neighbours.level(friend.at(180).s, it) in 1..3 })
    }
}
