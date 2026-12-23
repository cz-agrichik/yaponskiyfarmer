package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.game.Farm.plus
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.random.Random

/** Who asks. The names and the words are the app's (Texts.kt). */
enum class Customer { ONIGIRI, SCHOOL, NEIGHBOUR, INN, STATION, TEMPLE, TEAHOUSE, SHOP }

/** An order on the board: [goods] for [coins]. [from] — when it comes up (a place is empty for a while after a refusal). */
@Serializable
data class Order(val who: Customer, val goods: Map<Crop, Int>, val coins: Int, val from: Long = 0)

/**
 * The deliveries: the only way to earn coins. Three orders hang on the board; they ask only for what the farm can grow now, and as much as
 * its beds give in a harvest or two. A refused order is replaced in a couple of minutes, a delivered one — at once.
 */
object Orders {
    /** Is it on the board already, and is there enough in the barn? */
    fun ready(s: Save, o: Order, now: Long) = o.from <= now && o.goods.all { (c, n) -> s.has(c) >= n }

    /** Every empty place gets an order. */
    fun fill(save: Save): Save {
        var s = save
        while (s.orders.size < Balance.ORDERS) s = s.copy(orders = s.orders + make(s, 0), ordersMade = s.ordersMade + 1)
        return s
    }

    fun deliver(s: Save, n: Int, now: Long): Save? {
        val o = s.orders.getOrNull(n) ?: return null
        if (!ready(s, o, now)) return null
        var stock = s.stock
        for ((c, k) in o.goods) stock = stock.plus(c, -k)
        return replace(s.copy(stock = stock, coins = s.coins + o.coins, deliveries = s.deliveries + 1), n, 0)
    }

    fun refuse(s: Save, n: Int, now: Long): Save? = if (s.orders.getOrNull(n)?.let { it.from <= now } != true) null else replace(s, n, now + Balance.ORDER_WAIT_MS)

    private fun replace(s: Save, n: Int, from: Long): Save {
        val rest = s.copy(orders = s.orders.filterIndexed { i, _ -> i != n })
        return s.copy(orders = s.orders.toMutableList().also { it[n] = make(rest, from) }, ordersMade = s.ordersMade + 1)
    }

    private fun make(s: Save, from: Long): Order {
        // the first one of all fits the first harvest: it is a part of the lesson
        if (s.ordersMade == 0 && s.deliveries == 0) return Order(Customer.ONIGIRI, mapOf(Crop.RICE to Balance.FIRST_ORDER), Balance.FIRST_ORDER_COINS)
        val rnd = Random(s.ordersMade * 7919 + 17)
        val crops = Crop.entries.filter { s.beds(it) > 0 }.ifEmpty { listOf(Crop.RICE) }.shuffled(rnd)
        val picked = crops.take(if (crops.size > 1 && rnd.nextInt(5) < 2) 2 else 1)
        val goods = picked.sorted().associateWith { c ->
            val harvest = s.beds(c).coerceAtLeast(1) * c.harvest
            (harvest * (.4f + rnd.nextFloat()) / picked.size).roundToInt().coerceIn(c.harvest, 60)
        }
        // a little over the plain price, a mixed order — a little more
        val coins = goods.entries.sumOf { (c, n) -> n * c.price } * (1f + rnd.nextFloat() * .3f + if (picked.size > 1) .15f else 0f)
        val busy = s.orders.map { it.who }.toSet()
        return Order((Customer.entries - busy).random(rnd), goods, coins.roundToInt() + 2, from)
    }
}
