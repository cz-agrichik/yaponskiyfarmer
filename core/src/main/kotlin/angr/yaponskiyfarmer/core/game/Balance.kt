package angr.yaponskiyfarmer.core.game

import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToInt

/** All the numbers of the game are here. */
object Balance {
    // the field
    const val FIELD = 6
    const val HOUSE = 2              // the house takes HOUSE × HOUSE squares in the far corner
    const val START_PLOTS = 4        // open from the start: the squares nearest to the house

    // the land: with the head (kotodama) or the hard way (coins). Each price has a count of its own: n — how many squares were bought for the same thing before
    const val LAND_KOTO = 40
    const val LAND_COINS = 40
    const val LAND_KOTO_UP = 18      // %: the next square costs so much more than the one before
    const val LAND_COINS_UP = 30
    fun landKoto(n: Int) = (LAND_KOTO * (1 + LAND_KOTO_UP / 100.0).pow(n)).roundToInt()
    fun landCoins(n: Int) = (LAND_COINS * (1 + LAND_COINS_UP / 100.0).pow(n)).roundToInt()

    // the prices of what grows: docs/BALANCE.md. The measure of everything is a minute of a rice paddy
    const val MINUTE = 2.0           // coins such a minute is worth
    const val CROP_UP = 15           // %: a minute of each next crop is worth so much more than of the one before
    // the seeds: sown anew every time. What is «var» here and below the balancer (core/src/test, Balancer.kt) tries with other values; the game never changes it
    var SEED = 20                    // %: the seeds for a square cost so much of its harvest
    const val FINE = 3               // the fine sort gives so many times more
    var FINE_KOTO = mapOf(Crop.RICE to 2, Crop.DAIKON to 3, Crop.STRAWBERRY to 4)   // and costs so many petals a square: docs/balance-report.md, 5
    val FINE_CROPS get() = FINE_KOTO.keys

    // orders for money: the truck brings them from the town
    /** An order asks for one crop, for two or for three; what comes more often than what — [chance], what it pays — [pays], % of the plain price. */
    class Kind(val chance: Int, val pays: IntRange)
    val ORDER_KINDS = listOf(Kind(3, 100..130), Kind(2, 130..150), Kind(1, 150..200))
    const val ORDERS = 3             // on the board at once
    var ORDER_PART = .2 to .6        // what part of the squares it takes to grow one, however many crops are in it
    const val ORDER_MOST = 14        // squares, at the most
    var ORDER_WAIT_MS = 3 * 60_000L  // a place on the board is empty for so long: after a delivery as well as after «another one, please»
    // …and what the neighbours ask for. They pay in coins and in hearts, and a heart is worth a coin
    const val ASK_UP = 50            // %: coins and hearts together — from the plain price up to so much more
    val ASK_PAYS = .3 to .6          // coins alone: such a part of the plain price; the rest is hearts
    val ASK_PART = .1 to .3
    const val ASK_MOST = 8
    var ASK_KOTO = 1 to 1            // petals besides the goods: so many, and so many more for each square it takes to grow them
    fun askKoto(goods: Map<Crop, Int>) = ASK_KOTO.first + goods.entries.sumOf { (c, n) -> n / c.harvest } * ASK_KOTO.second
    var ASK_WAIT_MS = 10 * 60_000L   // they don't ask every minute: nobody becomes a friend in one evening
    /** How many hearts it takes to each level of friendship, all in all. */
    var LEVELS = listOf(50, 250, 900, 2700, 7000)
    const val LEVEL = 5              // %: what a neighbour gives for each level, for good…
    var LEVEL_WAIT = 15              // …and Natsu, whose gift is the shorter wait for the next order from the town
    const val FIRST_ORDER = 12       // rice: exactly the first harvest
    const val FIRST_ORDER_COINS = 30 // more than the seeds for the first bought square cost

    // what the family gets on the way to a new crop, in petals: docs/BALANCE.md
    var TREAT_KOTO = mapOf(Treat.TATAMI to 40, Treat.UNIFORM to 80, Treat.WORKWEAR to 120, Treat.KIMONO to 160)

    // the rain: all that grows gets ripe sooner
    const val RAIN_KOTO = 10
    const val RAIN_MS = 3 * 60_000L    // rice is ripe at once
    const val RAIN_WAIT_MS = 60_000L   // from one rain to the next

    // for the impatient: petals instead of waiting, so many for each minute left, a minute begun counts. docs/balance-report.md, 11
    var HURRY_KOTO = 1               // one square gets ripe at once
    var CALL_KOTO = 1                // an order from the town or a friend's wish comes at once
    private fun minutes(ms: Long) = ((ms + 59_999) / 60_000).toInt()
    fun hurryKoto(ms: Long) = minutes(ms) * HURRY_KOTO
    fun callKoto(ms: Long) = minutes(ms) * CALL_KOTO

    // small troubles on the farm: they happen only while the player is looking at it
    val TROUBLE_EVERY_MS = 120_000L..240_000L
    const val TROUBLE_MINUTES = 1.0    // the prize: what the whole field gives in so many minutes

    // cards
    const val CARDS = 10             // in a round, every one counts: also those that only show something new. The player's own number — Save.cards
    val CARDS_CHOICE = listOf(5, 10, 15, 20, 30)
    /** Learnt for good: it doesn't come any more. Until then a thing is in play, it may come in any round. */
    const val LEARNT = 4
    /** Signs, words, kanji and patterns learnt to one lesson, on the whole. The player said: something like that, we'll see. */
    const val UNITS_PER_LESSON = 25
    /** …and not fewer than this between two of them, unless nothing else is left to do. */
    const val UNITS_AT_LEAST = 16
    // how many things may be in play at once; a new one comes when another is learnt
    const val PLAY_SIGNS = 5         // the player's own number — Save.letters
    val PLAY_SIGNS_CHOICE = listOf(3, 5, 8, 12, 20)
    const val PLAY_WORDS = 5
    const val PLAY_KANJI = 3
    const val PLAY_PATTERNS = 3
    /** How often letters and words come, one against the other; it depends on how many letters are learnt. */
    fun lettersToWords(learnt: Int): Pair<Float, Float> = if (learnt < 12) 1f to 0f else if (learnt < 24) 2f to 1f else if (learnt < 36) 1f to 1f else 1f to 2f
    /** How many goals we go to at once, and how much more what lies on the way to each of them is wanted than the rest (Ways). By itself a thing is wanted from 0 to 1. */
    val GOALS = listOf(2f, 1.2f, .7f)
    /** Kanji and patterns come besides: one card to so many letters and words. But most of the sentences come in the turn of the words: see FAMILIAR. */
    const val PER_KANJI = 5
    const val PER_PHRASE = 2
    /** From this level on a word may stand in a sentence, and is asked there: recognised by itself, then used, then spelt — or used once more. */
    const val FAMILIAR = 2
    /** Letters on the table when a word of [letters] is put together: enough not to be guessed, few enough to be looked over — two rows, three for a long word. */
    fun tiles(letters: Int) = maxOf((letters + 4).coerceIn(8, 12), letters + 2)
    const val KOTO_ANSWER = 5        // a right answer
    // a sign, kana or kanji (the way of it — Ladder)
    const val KOTO_MEET = 1
    const val KOTO_TRACE = 2
    const val KOTO_WRITE = 10        // written from memory
    const val KOTO_WRITE_KANJI = 15
    /** The slips one may make in a sign; the last of them ends the try. */
    fun lives(strokes: Int) = if (strokes <= 2) 2 else 3
    /** What is left of the prize after so many slips, %. */
    fun prize(slips: Int) = when (slips) { 0 -> 100; 1 -> 60; else -> 40 }
    const val KOTO_HELLO = 10         // the teacher's present at the first meeting: exactly the first rain
    const val KOTO_LESSON = 10       // a test in a lesson answered at the first try, once
    const val KOTO_STORY = 10         // a right answer to a question about a story (the first time)
}

/**
 * What grows on the farm. The numbers: the time to ripen, how much a square gives. What the harvest and the seeds cost isn't written here, it
 * follows from the time and from the place in this list: the next crop is always better than the one before.
 */
enum class Crop(val growMs: Long, val harvest: Int) {
    RICE(3 * 60_000L, 3),
    DAIKON(5 * 60_000L, 3),
    STRAWBERRY(8 * 60_000L, 4),
    SOY(12 * 60_000L, 5),
    WASABI(18 * 60_000L, 2),
    WATERMELON(25 * 60_000L, 2),
    TEA(35 * 60_000L, 6);

    /** Coins a minute of a square with it is worth. */
    val minute: Double get() = Balance.MINUTE * (1 + Balance.CROP_UP / 100.0).pow(ordinal)
    /** The plain price of the whole harvest of a square… */
    val worth: Double get() = minute * growMs / 60_000
    /** …and of one. */
    val price: Double get() = worth / harvest
}

/** What is sown on a square: plain seeds for coins or the [fine] sort for petals. The harvest is the same thing, there is only more of it. */
@Serializable
data class Seed(val crop: Crop, val fine: Boolean = false) {
    val harvest: Int get() = crop.harvest * if (fine) Balance.FINE else 1
    /** How the bag calls it in the save. Don't change. */
    val key: String get() = crop.name + if (fine) "*" else ""
    /** The price for a square, in coins… */
    val coins: Int get() = if (fine) 0 else (crop.worth * Balance.SEED / 100).roundToInt().coerceAtLeast(1)
    /** …or in petals. */
    val koto: Int get() = if (fine) Balance.FINE_KOTO.getValue(crop) else 0
}
