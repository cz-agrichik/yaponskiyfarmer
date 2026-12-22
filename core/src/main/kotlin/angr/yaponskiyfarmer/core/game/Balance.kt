package angr.yaponskiyfarmer.core.game

/** All the numbers of the game are here. */
object Balance {
    // the field
    const val FIELD = 6
    const val HOUSE = 2              // the house takes HOUSE × HOUSE squares in the far corner
    const val START_PLOTS = 4        // open from the start: the squares nearest to the house

    // rice
    const val GROW_MS = 3 * 60_000L
    const val HARVEST = 3            // rice from a plot
    const val RICE_PRICE = 2         // coins for one rice

    // a new plot: with the head (kotodama) or the hard way (coins); n — how many were bought before
    fun plotKoto(n: Int) = 8 + n / 2
    fun plotCoins(n: Int) = 40 + 12 * n

    // the rain: all that grows gets ripe sooner
    const val RAIN_KOTO = 5
    const val RAIN_MS = 60_000L

    // cards
    const val ROUND = 8              // questions in a round
    const val NEW_PER_ROUND = 4
    const val SHAKY_MAX = 12         // this many words on level 1 — no new ones until they are repeated
    const val LEVEL_MAX = 5
    const val KOTO_ANSWER = 1        // a right answer
    const val KOTO_DUE = 2           // a right answer on a word that was due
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
