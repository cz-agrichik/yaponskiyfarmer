package angr.yaponskiyfarmer.core.game

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.random.Random

/** Those whom one can be friends with: two neighbours, and the one who drives the truck. The names are used in village/chats.txt and in the save. [after] — so many missions have to be over before they come with a wish. */
enum class Neighbour(val after: Int) {
    /** Everything ripens sooner. */
    TANAKA(0),
    /** The postman: the orders for money pay more. */
    KENTA(1),
    /** She drives the truck: the orders from the town come sooner. */
    NATSU(2),
}

/** What a neighbour asks for: [goods] and some petals ([koto]) for [coins] and [hearts]. [line] — which of their reasons they tell. */
@Serializable
data class Ask(override val goods: Map<Crop, Int>, override val coins: Int, val hearts: Int, val line: Int = 0, override val from: Long = 0, override val koto: Int = 0) : Wish

/**
 * The neighbours pay partly in coins and partly in hearts; one heart is worth one coin.
 * Hearts make levels of friendship, each level — some more per cent of what this neighbour helps with, for good; with the first one
 * comes a thing that stands on the farm since. They ask rarely: friendship can't be hurried.
 */
object Neighbours {
    /** Those who ask for something already: the first one — after the first order was delivered. All of them are there from the start. */
    fun here(s: Save): List<Neighbour> = if (s.deliveries == 0) emptyList() else Neighbour.entries.filter { s.missions >= it.after }

    fun hearts(s: Save, n: Neighbour) = s.hearts[n] ?: 0
    fun level(s: Save, n: Neighbour) = Balance.LEVELS.count { hearts(s, n) >= it }
    /** What the neighbour gives now, %… */
    fun gift(s: Save, n: Neighbour) = gift(n, level(s, n))
    /** …and at a level. */
    fun gift(n: Neighbour, level: Int) = level * if (n == Neighbour.NATSU) Balance.LEVEL_WAIT else Balance.LEVEL
    /** How many hearts, all in all, the next level takes; null — they are all there. */
    fun next(s: Save, n: Neighbour): Int? = Balance.LEVELS.firstOrNull { it > hearts(s, n) }
    /** The way from the last level to the next one, 0…1. */
    fun part(s: Save, n: Neighbour): Float {
        val k = level(s, n); val to = Balance.LEVELS.getOrNull(k) ?: return 1f; val from = if (k == 0) 0 else Balance.LEVELS[k - 1]
        return (hearts(s, n) - from) / (to - from).toFloat()
    }

    fun fill(save: Save): Save = here(save).fold(save) { s, n -> if (n in s.asks) s else ask(s, n, 0) }

    fun deliver(s: Save, n: Neighbour, now: Long): Save? {
        val a = s.asks[n] ?: return null
        if (!Orders.ready(s, a, now)) return null
        return fill(ask(add(Orders.hand(s, a), n, a.hearts), n, now + Balance.ASK_WAIT_MS))
    }
    fun refuse(s: Save, n: Neighbour, now: Long): Save? = if (s.asks[n]?.let { it.from <= now } != true) null else ask(s, n, now + Balance.ASK_WAIT_MS)
    /** To ask whether they need something, for petals: the next wish comes at once. */
    fun call(s: Save, n: Neighbour, now: Long): Save? {
        val a = s.asks[n]?.takeIf { it.from > now } ?: return null; val price = Balance.callKoto(a.from - now)
        return if (s.koto < price) null else s.copy(koto = s.koto - price, asks = s.asks + (n to a.copy(from = now)))
    }
    fun add(s: Save, n: Neighbour, hearts: Int) = s.copy(hearts = s.hearts + (n to hearts(s, n) + hearts))

    private fun ask(s: Save, n: Neighbour, from: Long) = s.copy(asks = s.asks + (n to make(s, from)), asksMade = s.asksMade + 1)
    private fun make(s: Save, from: Long): Ask {
        val rnd = Random(s.asksMade * 6101 + 29)
        val goods = Orders.goods(s, rnd, Balance.ASK_PART, Balance.ASK_MOST)
        val plain = Orders.plain(goods)
        // both are drawn by themselves: how generous the neighbour is on the whole, and how much of it is coins
        val all = plain * (1 + rnd.nextDouble() * Balance.ASK_UP / 100)
        val coins = plain * (Balance.ASK_PAYS.first + (Balance.ASK_PAYS.second - Balance.ASK_PAYS.first) * rnd.nextDouble())
        return Ask(goods, coins.roundToInt(), (all.roundToInt() - coins.roundToInt()).coerceAtLeast(1), rnd.nextInt(1000), from, Balance.askKoto(goods))
    }
}
