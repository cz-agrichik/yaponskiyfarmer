package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.learn.Alphabet
import angr.yaponskiyfarmer.core.learn.Kana
import angr.yaponskiyfarmer.core.learn.WordState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A square of the field. [sownAt] — when the rice was planted (ms since 1970): it grows while the game is closed, too. */
@Serializable
data class Plot(val open: Boolean = false, val sownAt: Long? = null)

/** Everything that is saved. New fields — with defaults, so that old saves still open. */
@Serializable
data class Save(
    val version: Int = VERSION,
    val plots: List<Plot> = Field.start(),
    val rice: Int = 0,
    val coins: Int = 0,
    val koto: Int = 0,
    val harvests: Int = 0,
    val words: Map<String, WordState> = emptyMap(),
    // since 0.2
    val rains: Int = 0,
    val sold: Int = 0,
    val tutorial: Int = Tutorial.NEW,
    /** How many of the lesson's steps are paid for: going through it again pays nothing. */
    val tutorialPaid: Int = 0,
    val helpSeen: Boolean = false,
    /** Decks switched off. */
    val off: Set<String> = emptySet(),
    /** Words the reader asked to remember and hasn't met in the cards yet: they come first. */
    val wanted: List<String> = emptyList(),
    /** Stories read to the end, with the questions answered. */
    val read: Set<String> = emptySet(),
    /** How the reader shows the text: Script's name. */
    val script: String = "KIRIJI",
    // since 0.3
    /** The kana learnt, by the sign: the same levels as the words'. */
    val signs: Map<String, WordState> = emptyMap(),
) {
    val bought: Int get() = plots.count { it.open } - Balance.START_PLOTS

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 2
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        /** null — the text is not a save (or not of this field's size). */
        fun fromJson(text: String): Save? =
            runCatching { json.decodeFromString(serializer(), text) }.getOrNull()?.takeIf { it.plots.size == Field.SIZE * Field.SIZE }?.let { mend(it) }

        /** 1 → 2: the lesson got a step (the alphabet) in the middle, so its numbers moved. Whoever was inside starts it over: what is done counts at once. */
        private fun mend(s: Save) = if (s.version >= VERSION) s else s.copy(version = VERSION, tutorial = if (s.tutorial in 0 until Tutorial.OVER) 0 else s.tutorial, tutorialPaid = if (s.tutorialPaid > 1) s.tutorialPaid + 1 else s.tutorialPaid)
    }
}

object Field {
    const val SIZE = Balance.FIELD
    fun index(u: Int, v: Int) = v * SIZE + u
    fun inside(u: Int, v: Int) = u in 0 until SIZE && v in 0 until SIZE
    fun isHouse(u: Int, v: Int) = u < Balance.HOUSE && v < Balance.HOUSE
    fun isHouse(i: Int) = isHouse(i % SIZE, i / SIZE)

    fun start(): List<Plot> {
        val near = (0 until SIZE * SIZE).filter { !isHouse(it) }.sortedBy { val u = it % SIZE; val v = it / SIZE; (u - 2.4) * (u - 2.4) + (v - 2.4) * (v - 2.4) }
        val open = near.take(Balance.START_PLOTS).toSet()
        return List(SIZE * SIZE) { Plot(open = it in open) }
    }
}

/** What a square is right now; what a tap on it does follows from this. */
enum class Look { HOUSE, CLOSED, EMPTY, GROWING, RIPE }

/** The player's deeds. Each takes the save and returns a new one; null — not possible now. */
object Farm {
    fun look(s: Save, i: Int, now: Long): Look = when {
        Field.isHouse(i) -> Look.HOUSE
        !s.plots[i].open -> Look.CLOSED
        s.plots[i].sownAt == null -> Look.EMPTY
        growth(s.plots[i], now) >= 1f -> Look.RIPE
        else -> Look.GROWING
    }

    /** 0…1 */
    fun growth(p: Plot, now: Long): Float = ((now - (p.sownAt ?: now)).toFloat() / Balance.GROW_MS).coerceIn(0f, 1f)
    fun msLeft(p: Plot, now: Long): Long = p.sownAt?.let { (it + Balance.GROW_MS - now).coerceIn(0, Balance.GROW_MS) } ?: 0

    fun sow(s: Save, i: Int, now: Long): Save? =
        if (look(s, i, now) != Look.EMPTY) null else s.copy(plots = s.plots.with(i, s.plots[i].copy(sownAt = now)))

    fun harvest(s: Save, i: Int, now: Long): Save? =
        if (look(s, i, now) != Look.RIPE) null
        else s.copy(plots = s.plots.with(i, s.plots[i].copy(sownAt = null)), rice = s.rice + Balance.HARVEST, harvests = s.harvests + 1)

    fun sell(s: Save): Save? = if (s.rice == 0) null else s.copy(rice = 0, coins = s.coins + s.rice * Balance.RICE_PRICE, sold = s.sold + s.rice)

    fun openWithKoto(s: Save, i: Int): Save? {
        val price = Balance.plotKoto(s.bought)
        return if (Field.isHouse(i) || s.plots[i].open || s.koto < price) null else s.copy(koto = s.koto - price, plots = s.plots.with(i, Plot(open = true)))
    }

    fun openWithCoins(s: Save, i: Int): Save? {
        val price = Balance.plotCoins(s.bought)
        return if (Field.isHouse(i) || s.plots[i].open || s.coins < price) null else s.copy(coins = s.coins - price, plots = s.plots.with(i, Plot(open = true)))
    }

    fun growing(s: Save, now: Long) = s.plots.indices.count { look(s, it, now) == Look.GROWING }

    fun rain(s: Save, now: Long): Save? {
        if (s.koto < Balance.RAIN_KOTO || growing(s, now) == 0) return null
        // the very first rain, the one grandma calls in the lesson, ripens everything at once
        val by = if (Tutorial.step(s) == Tutorial.Step.RAIN) Balance.GROW_MS else Balance.RAIN_MS
        return s.copy(koto = s.koto - Balance.RAIN_KOTO, rains = s.rains + 1, plots = s.plots.map { p -> if (p.sownAt == null) p else p.copy(sownAt = p.sownAt - by) })
    }

    /** What grandma suggests. */
    enum class Hint { HARVEST, SOW, SELL, OPEN, KANA_FIRST, KANA, LEARN_FIRST, LEARN, WAIT }

    fun hint(s: Save, now: Long): Hint {
        val looks = s.plots.indices.map { look(s, it, now) }
        val dueWords = s.words.values.count { it.due <= now }
        return when {
            Look.RIPE in looks -> Hint.HARVEST
            Look.EMPTY in looks -> Hint.SOW
            s.signs.isEmpty() -> Hint.KANA_FIRST
            Look.CLOSED in looks && (s.koto >= Balance.plotKoto(s.bought) || s.coins >= Balance.plotCoins(s.bought)) -> Hint.OPEN
            s.rice > 0 -> Hint.SELL
            // the alphabet goes before the words
            s.signs.values.any { it.due <= now } || Kana.plain(Alphabet.HIRAGANA).any { it.text !in s.signs } -> Hint.KANA
            s.words.isEmpty() -> Hint.LEARN_FIRST
            dueWords > 0 || s.koto < Balance.RAIN_KOTO -> Hint.LEARN
            else -> Hint.WAIT
        }
    }

    private fun List<Plot>.with(i: Int, p: Plot) = toMutableList().also { it[i] = p }
}
