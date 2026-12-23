package angr.yaponskiyfarmer.core.game

/** All the numbers of the game are here. */
object Balance {
    // the field
    const val FIELD = 6
    const val HOUSE = 2              // the house takes HOUSE × HOUSE squares in the far corner
    const val START_PLOTS = 4        // open from the start: the squares nearest to the house

    // the land: with the head (kotodama) or the hard way (coins); n — how many squares were bought before
    fun landKoto(n: Int) = 8 + n / 2
    fun landCoins(n: Int) = 40 + 12 * n
    /** What is given back for a bed: this part of its price. The square stays the player's. */
    fun bedBack(crop: Crop) = crop.bed / 2

    // orders
    const val ORDERS = 3             // on the board at once
    const val ORDER_WAIT_MS = 2 * 60_000L   // after «another one, please»
    const val FIRST_ORDER = 12       // rice: exactly the first harvest
    const val FIRST_ORDER_COINS = 30 // enough for a paddy on the first bought square

    // the rain: all that grows gets ripe sooner
    const val RAIN_KOTO = 5
    const val RAIN_MS = 60_000L

    // cards
    const val ROUND = 8              // questions in a round
    const val NEW_PER_ROUND = 4
    const val NEW_KANJI = 3          // each is met, traced, recognised, read and written: more is too much at once
    const val SHAKY_MAX = 12         // this many words on level 1 — no new ones until they are repeated
    const val LEVEL_MAX = 5
    const val KANJI_FIRM = 3         // from this level on the reader doesn't write the reading over a kanji
    const val KOTO_ANSWER = 1        // a right answer
    const val KOTO_DUE = 2           // a right answer on a word that was due
    const val KOTO_LESSON = 2       // a test in a lesson answered at the first try, once
    const val KOTO_STORY = 2         // a right answer to a question about a story (the first time)
    fun repeatAfter(level: Int): Long = when (level) {
        1 -> 10 * MIN
        2 -> DAY
        3 -> 3 * DAY
        4 -> 7 * DAY
        else -> 21 * DAY
    }
    private const val MIN = 60_000L
    private const val DAY = 24 * 60 * MIN
}

/** What grows on the farm; a bed is for one crop. The numbers: the bed's price, the time to ripen, how much a bed gives, coins for one. */
enum class Crop(val bed: Int, val growMs: Long, val harvest: Int, val price: Int) {
    RICE(20, 3 * 60_000L, 3, 2),
    DAIKON(40, 5 * 60_000L, 3, 4),
    STRAWBERRY(80, 8 * 60_000L, 4, 6),
}
