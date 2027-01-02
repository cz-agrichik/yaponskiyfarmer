package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.game.Farm.plus
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.random.Random

/** Who buys for money. The names and the words are the app's (Texts.kt). */
enum class Customer { ONIGIRI, SCHOOL, INN, STATION, TEAHOUSE, SHOP, HOTEL, FIRM }

/** Something asked for: [goods] for [coins]. [from] — when it comes up: there is always a while between two of them. */
interface Wish { val goods: Map<Crop, Int>; val coins: Int; val from: Long; /** Petals it takes besides the goods. */ val koto: Int get() = 0 }

/** An order for money. */
@Serializable
data class Order(val who: Customer, override val goods: Map<Crop, Int>, override val coins: Int, override val from: Long = 0) : Wish

/**
 * The deliveries: the only way to earn coins. Three orders come with the truck, besides them each neighbour may ask for something (Neighbours).
 * Both ask only for what the farm can grow now, in whole squares: «nine of rice» is three squares of it. Delivered or refused, the next one takes its time to come.
 */
object Orders {
    /** Is it on the board already, and is there enough in the barn? */
    fun ready(s: Save, o: Wish, now: Long) = o.from <= now && s.koto >= o.koto && o.goods.all { (c, n) -> s.has(c) >= n }

    /** Every empty place gets an order. */
    fun fill(save: Save): Save {
        var s = save
        while (s.orders.size < Balance.ORDERS) s = s.copy(orders = s.orders + make(s, 0), ordersMade = s.ordersMade + 1)
        return Neighbours.fill(s)
    }

    fun deliver(s: Save, n: Int, now: Long): Save? {
        val o = s.orders.getOrNull(n) ?: return null
        if (!ready(s, o, now)) return null
        return Neighbours.fill(replace(hand(s, o), n, now + wait(s)))
    }
    /** How long the next order takes to come: friends of Natsu wait less. */
    fun wait(s: Save): Long = Balance.ORDER_WAIT_MS * (100 - Neighbours.gift(s, Neighbour.NATSU)) / 100
    /** The goods leave the barn, and the petals the purse; the coins come. */
    internal fun hand(s: Save, o: Wish) = s.copy(stock = o.goods.entries.fold(s.stock) { m, (c, k) -> m.plus(c, -k) }, coins = s.coins + o.coins, koto = s.koto - o.koto, deliveries = s.deliveries + 1)

    fun refuse(s: Save, n: Int, now: Long): Save? = if (s.orders.getOrNull(n)?.let { it.from <= now } != true) null else replace(s, n, now + wait(s))

    /** The next order comes at once, for petals. */
    fun call(s: Save, n: Int, now: Long): Save? {
        val o = s.orders.getOrNull(n)?.takeIf { it.from > now } ?: return null; val price = Balance.callKoto(o.from - now)
        return if (s.koto < price) null else s.copy(koto = s.koto - price, orders = s.orders.toMutableList().also { it[n] = o.copy(from = now) })
    }

    private fun replace(s: Save, n: Int, from: Long): Save {
        val rest = s.copy(orders = s.orders.filterIndexed { i, _ -> i != n })
        return s.copy(orders = s.orders.toMutableList().also { it[n] = make(rest, from) }, ordersMade = s.ordersMade + 1)
    }

    private fun make(s: Save, from: Long): Order {
        // the first one of all fits the first harvest: it is a part of the lesson
        if (s.ordersMade == 0 && s.deliveries == 0) return Order(Customer.ONIGIRI, mapOf(Crop.RICE to Balance.FIRST_ORDER), Balance.FIRST_ORDER_COINS)
        val rnd = Random(s.ordersMade * 7919 + 17)
        // how many crops: as many as the farm knows already, at the most
        val kinds = Balance.ORDER_KINDS.take(Farm.known(s).size)
        var draw = rnd.nextInt(kinds.sumOf { it.chance }); val kind = kinds.first { draw -= it.chance; draw < 0 }
        val goods = goods(s, rnd, Balance.ORDER_PART, Balance.ORDER_MOST, kinds.indexOf(kind) + 1)
        val coins = plain(goods) * (kind.pays.first + (kind.pays.last - kind.pays.first) * rnd.nextDouble()) / 100 * (1 + Neighbours.gift(s, Neighbour.KENTA) / 100.0)
        val busy = s.orders.map { it.who }.toSet()
        return Order((Customer.entries - busy).random(rnd), goods, coins.roundToInt(), from)
    }

    /** What to ask for: so many [kinds] of what the farm can grow, each crop as likely as any other; all together — as much as a [part] of the player's squares gives. */
    internal fun goods(s: Save, rnd: Random, part: Pair<Double, Double>, most: Int, kinds: Int = 1): Map<Crop, Int> {
        val squares = (s.plots.count { it.open } * (part.first + (part.second - part.first) * rnd.nextDouble())).roundToInt().coerceIn(kinds, most)
        val picked = Farm.known(s).shuffled(rnd).take(kinds).sorted()
        return picked.withIndex().associate { (i, c) -> c to c.harvest * ((squares + i) / picked.size) }
    }
    /** What goods cost by the plain price. */
    fun plain(goods: Map<Crop, Int>) = goods.entries.sumOf { (c, n) -> n * c.price }

    /** How much of a crop is asked for over what is in the barn and on the field: what is worth sowing. [bag] — and over what the seeds in the bag will give: what is worth buying. */
    fun lacks(s: Save, c: Crop, now: Long, bag: Boolean = false): Int {
        val asked = (s.orders + s.asks.values).filter { it.from <= now }.sumOf { it.goods[c] ?: 0 }
        return (asked - s.has(c) - s.plots.sumOf { p -> p.seed?.takeIf { it.crop == c }?.harvest ?: 0 } - (if (bag) listOf(Seed(c), Seed(c, true)).sumOf { s.seeds(it) * it.harvest } else 0)).coerceAtLeast(0)
    }
}
