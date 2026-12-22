package angr.yaponskiyfarmer.core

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
        assertNull("not ripe", Farm.harvest(s, first, 1000 + Balance.GROW_MS - 1))
        val h = Farm.harvest(s, first, 1000 + Balance.GROW_MS)!!
        assertEquals(Balance.HARVEST, h.rice)
        assertEquals(Balance.HARVEST * Balance.RICE_PRICE, Farm.sell(h)!!.coins)
        assertNull(Farm.sell(Save()))
        assertEquals("the phone's clock went back", Look.GROWING, Farm.look(s, first, 0))
    }

    @Test fun plots() {
        val closed = Save().plots.indices.first { !Save().plots[it].open && !Field.isHouse(it) }
        assertNull(Farm.openWithKoto(Save(), closed))
        assertNull("the house is not for sale", Farm.openWithKoto(Save(koto = 999), 0))
        val s = Farm.openWithKoto(Save(koto = 10), closed)!!
        assertEquals(10 - Balance.plotKoto(0), s.koto)
        assertTrue(s.plots[closed].open)
        assertEquals(1, s.bought)
        assertNotNull(Farm.openWithCoins(Save(coins = 100), closed))
    }

    @Test fun rain() {
        assertNull("nothing grows", Farm.rain(Save(koto = 50), 0))
        val s = Farm.sow(Save(koto = 50), first, 0)!!
        val r = Farm.rain(s, 0)!!
        assertEquals(Balance.GROW_MS - Balance.RAIN_MS, Farm.msLeft(r.plots[first], 0))
    }

    @Test fun saves() {
        val s = Farm.sow(Save(rice = 3, koto = 7, words = mapOf("mizu" to WordState(2, 5))), first, 9)!!
        assertEquals(s, Save.fromJson(s.toJson()))
        assertNull(Save.fromJson("oops"))
        assertEquals("an old save, a field from the future", 5, Save.fromJson("""{"coins":5,"later":true}""")!!.coins)
    }

    /** How long the whole field takes: with cards and without. Prints the numbers — for tuning Balance. */
    @Test fun pace() {
        fun run(learn: Boolean): Pair<Int, List<String>> {
            var s = Save()
            val log = ArrayList<String>()
            val rnd = Random(5)
            var min = 0
            while (s.plots.count { it.open } < 32) {
                val now = min * 60_000L
                for (i in s.plots.indices) { Farm.harvest(s, i, now)?.let { s = it }; Farm.sow(s, i, now)?.let { s = it } }
                Farm.sell(s)?.let { s = it }
                if (learn && min % 6 == 0) {   // a round takes about two minutes; one round in six minutes
                    val r = Round(Words.n5, s.words, now, rnd)
                    while (r.card != null) { if (r.card !is Card.Intro) r.answer(rnd.nextInt(8) > 0, now); r.next() }
                    s = s.copy(koto = s.koto + r.earned, words = r.progress)
                }
                while (true) {
                    val i = s.plots.indices.firstOrNull { Farm.look(s, it, now) == Look.CLOSED } ?: break
                    s = (Farm.openWithKoto(s, i) ?: Farm.openWithCoins(s, i)) ?: break
                    if (s.bought % 7 == 0) log += "${s.bought} — ${min} мин"
                }
                min += 3
                assertTrue("never ends", min < 100_000)
            }
            return min to log
        }
        val with = run(true); val without = run(false)
        println("Всё поле: с карточками ${with.first} мин ${with.second}, без карточек ${without.first} мин ${without.second}")
        assertTrue(with.first < without.first)
    }
}
