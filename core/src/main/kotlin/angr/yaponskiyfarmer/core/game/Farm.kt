package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.learn.Course
import angr.yaponskiyfarmer.core.learn.Pace
import angr.yaponskiyfarmer.core.learn.Strand
import angr.yaponskiyfarmer.core.learn.Task
import angr.yaponskiyfarmer.core.learn.WordState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A square of the field. [open] — the land is bought; [bed] — what is built on it (null — bare land);
 * [sownAt] — when it was planted (ms since 1970): it grows while the game is closed, too.
 */
@Serializable
data class Plot(val open: Boolean = false, val sownAt: Long? = null, val bed: Crop? = null)

/** Everything that is saved. New fields — with defaults, so that old saves still open. */
@Serializable
data class Save(
    val version: Int = VERSION,
    val plots: List<Plot> = Field.start(),
    /** Before 0.4 the rice lay here; now — in [stock]. */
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
    // since 0.4
    /** What lies in the barn. */
    val stock: Map<Crop, Int> = emptyMap(),
    /** Everything ever harvested: the missions count it. */
    val grown: Map<Crop, Int> = emptyMap(),
    /** The board: a place for each order, see Orders. */
    val orders: List<Order> = emptyList(),
    /** How many orders have been made up — the seed of the next one. */
    val ordersMade: Int = 0,
    val deliveries: Int = 0,
    /** How many missions are over and paid for. */
    val missions: Int = 0,
    // since 0.5
    /** The lessons taken at school. */
    val lessons: Set<String> = emptySet(),
    // since 0.6
    /** What the player studies and how much; a subject not named — as usual. */
    val plan: Map<Strand, Pace> = emptyMap(),
    /** Rounds and lessons finished — the seed of the next draw — and what the last one was about. See Course. */
    val rounds: Int = 0,
    val last: Strand? = null,
    // since 0.7
    /** Who plays: how to address them; empty — they haven't said. */
    val name: String = "",
    /** The language the player speaks: that of the game's texts. */
    val language: Language = Language.RU,
    // since 0.8
    /** The kanji learnt, by the sign: the same levels as the words'. */
    val kanji: Map<String, WordState> = emptyMap(),
) {
    fun pace(k: Strand): Pace = plan[k] ?: Pace.NORMAL
    fun learns(k: Strand): Boolean = pace(k) != Pace.OFF
    /** Another pace for a subject. The last one can't be switched off: null. */
    fun plan(k: Strand, p: Pace): Save? = copy(plan = plan + (k to p)).takeIf { s -> Strand.taught.any { s.learns(it) } }
    /** Only these subjects, as usual. */
    fun only(vararg k: Strand): Save = copy(plan = Strand.taught.associateWith { if (it in k) Pace.NORMAL else Pace.OFF })
    fun finished(k: Strand): Save = copy(rounds = rounds + 1, last = k)

    /** The farm from the very beginning; everything learnt, the stories read and the choice of what to study stay. */
    fun newGame() = Save(words = words, signs = signs, lessons = lessons, wanted = wanted, off = off, read = read, script = script, plan = plan, rounds = rounds, last = last, name = name, language = language, kanji = kanji)
    /** As after the installation: only who plays stays, that is no progress. */
    fun wiped() = Save(name = name, language = language)

    /** Squares of land bought. */
    val bought: Int get() = plots.count { it.open } - Balance.START_PLOTS
    fun has(c: Crop) = stock[c] ?: 0
    fun beds(c: Crop) = plots.count { it.bed == c }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 5
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        /** null — the text is not a save (or not of this field's size). */
        fun fromJson(text: String): Save? =
            runCatching { json.decodeFromString(serializer(), text) }.getOrNull()?.takeIf { it.plots.size == Field.SIZE * Field.SIZE }?.let { mend(it) }

        /** Old saves. When the lesson's steps move, whoever was inside starts it over: what is done counts at once, what is paid isn't paid again. */
        private fun mend(old: Save): Save {
            var s = old
            fun lesson(paid: (Int) -> Int) = s.copy(tutorial = if (s.tutorial in 0 until Tutorial.OVER) 0 else s.tutorial, tutorialPaid = paid(s.tutorialPaid))
            // 0.2 → 0.3: the alphabet became the second step
            if (s.version < 2) s = lesson { if (it > 1) it + 1 else it }.copy(version = 2)
            // 0.3 → 0.4: every open square was a paddy; the rice moved to the barn; building and the mission became steps
            if (s.version < 3) s = lesson { it + (if (it > 6) 1 else 0) + (if (it > 7) 1 else 0) }.let { x ->
                x.copy(version = 3, plots = x.plots.map { if (it.open) it.copy(bed = Crop.RICE) else it }, rice = 0, stock = mapOf(Crop.RICE to x.rice),
                    grown = mapOf(Crop.RICE to x.harvests * Crop.RICE.harvest), deliveries = if (x.sold > 0) 1 else 0)
            }
            // 0.4 → 0.5: school became the second step, the first two words are no step any more: the course brings them itself
            if (s.version < 4) s = lesson { if (it in 2..7) it + 1 else it }.copy(version = 4)
            // 0.7 → 0.8: the kanji can be learnt. Whoever chose only a thing or two at school didn't ask for them
            if (s.version < 5) s = s.copy(version = 5, plan = if ((Strand.taught - Strand.KANJI).count { s.learns(it) } <= 2) s.plan + (Strand.KANJI to Pace.OFF) else s.plan)
            return s
        }
    }
}

/** The languages the game speaks, each by its own name. So far all the texts are in Russian only. */
enum class Language(val own: String) { RU("Русский") }

object Field {
    const val SIZE = Balance.FIELD
    fun index(u: Int, v: Int) = v * SIZE + u
    fun inside(u: Int, v: Int) = u in 0 until SIZE && v in 0 until SIZE
    fun isHouse(u: Int, v: Int) = u < Balance.HOUSE && v < Balance.HOUSE
    fun isHouse(i: Int) = isHouse(i % SIZE, i / SIZE)

    fun start(): List<Plot> {
        val near = (0 until SIZE * SIZE).filter { !isHouse(it) }.sortedBy { val u = it % SIZE; val v = it / SIZE; (u - 2.4) * (u - 2.4) + (v - 2.4) * (v - 2.4) }
        val open = near.take(Balance.START_PLOTS).toSet()
        return List(SIZE * SIZE) { if (it in open) Plot(open = true, bed = Crop.RICE) else Plot() }
    }
}

/** What a square is right now; what a tap on it does follows from this. BARE — bought, nothing built; EMPTY — a bed with nothing sown. */
enum class Look { HOUSE, CLOSED, BARE, EMPTY, GROWING, RIPE }

/** The player's deeds. Each takes the save and returns a new one; null — not possible now. */
object Farm {
    fun look(s: Save, i: Int, now: Long): Look {
        val p = s.plots[i]
        return when {
            Field.isHouse(i) -> Look.HOUSE
            !p.open -> Look.CLOSED
            p.bed == null -> Look.BARE
            p.sownAt == null -> Look.EMPTY
            growth(p, now) >= 1f -> Look.RIPE
            else -> Look.GROWING
        }
    }

    /** 0…1 */
    fun growth(p: Plot, now: Long): Float = if (p.bed == null || p.sownAt == null) 0f else ((now - p.sownAt).toFloat() / p.bed.growMs).coerceIn(0f, 1f)
    fun msLeft(p: Plot, now: Long): Long = if (p.bed == null || p.sownAt == null) 0 else (p.sownAt + p.bed.growMs - now).coerceIn(0, p.bed.growMs)

    fun sow(s: Save, i: Int, now: Long): Save? =
        if (look(s, i, now) != Look.EMPTY) null else s.copy(plots = s.plots.with(i, s.plots[i].copy(sownAt = now)))

    fun harvest(s: Save, i: Int, now: Long): Save? {
        if (look(s, i, now) != Look.RIPE) return null
        val c = s.plots[i].bed!!
        return s.copy(plots = s.plots.with(i, s.plots[i].copy(sownAt = null)), stock = s.stock.plus(c, c.harvest), grown = s.grown.plus(c, c.harvest), harvests = s.harvests + 1)
    }

    // ---------------------------------------------------------------- the land and what is on it

    fun landWithKoto(s: Save, i: Int): Save? {
        val price = Balance.landKoto(s.bought)
        return if (Field.isHouse(i) || s.plots[i].open || s.koto < price) null else s.copy(koto = s.koto - price, plots = s.plots.with(i, Plot(open = true)))
    }

    fun landWithCoins(s: Save, i: Int): Save? {
        val price = Balance.landCoins(s.bought)
        return if (Field.isHouse(i) || s.plots[i].open || s.coins < price) null else s.copy(coins = s.coins - price, plots = s.plots.with(i, Plot(open = true)))
    }

    /** What may be built now: the missions open new crops. */
    fun known(s: Save): List<Crop> = listOf(Crop.RICE) + Missions.all.take(s.missions).mapNotNull { it.opens }

    fun build(s: Save, i: Int, c: Crop): Save? {
        val p = s.plots[i]
        return if (Field.isHouse(i) || !p.open || p.bed != null || c !in known(s) || s.coins < c.bed) null else s.copy(coins = s.coins - c.bed, plots = s.plots.with(i, Plot(open = true, bed = c)))
    }

    /** The bed is sold with all that grows on it; the land stays. The last bed isn't for sale: with no beds and no coins there would be no way on. */
    fun sellBed(s: Save, i: Int): Save? {
        val c = s.plots[i].bed ?: return null
        if (s.plots.count { it.bed != null } == 1) return null
        return s.copy(coins = s.coins + Balance.bedBack(c), plots = s.plots.with(i, Plot(open = true)))
    }

    // ---------------------------------------------------------------- the rain

    fun growing(s: Save, now: Long) = s.plots.indices.count { look(s, it, now) == Look.GROWING }

    fun rain(s: Save, now: Long): Save? {
        if (s.koto < Balance.RAIN_KOTO || growing(s, now) == 0) return null
        // the very first rain, the one grandma calls in the lesson, ripens everything at once
        val whole = Tutorial.step(s) == Tutorial.Step.RAIN
        return s.copy(koto = s.koto - Balance.RAIN_KOTO, rains = s.rains + 1, plots = s.plots.map { p -> if (p.sownAt == null || p.bed == null) p else p.copy(sownAt = p.sownAt - if (whole) p.bed.growMs else Balance.RAIN_MS) })
    }

    // ---------------------------------------------------------------- grandma

    enum class Hint { HARVEST, MISSION, ORDER, SOW, BUILD, OPEN, STUDY, WAIT }

    fun hint(s: Save, now: Long): Hint {
        val looks = s.plots.indices.map { look(s, it, now) }
        return when {
            Look.RIPE in looks -> Hint.HARVEST
            Missions.done(s) -> Hint.MISSION
            s.orders.any { Orders.ready(s, it, now) } -> Hint.ORDER
            Look.EMPTY in looks -> Hint.SOW
            Look.BARE in looks && s.coins >= Crop.RICE.bed -> Hint.BUILD
            s.signs.isEmpty() -> Hint.STUDY
            Look.CLOSED in looks && Look.BARE !in looks && (s.koto >= Balance.landKoto(s.bought) || s.coins >= Balance.landCoins(s.bought) + Crop.RICE.bed) -> Hint.OPEN
            s.koto < Balance.RAIN_KOTO || Course.next(s, now).let { it !is Task.Early && it !is Task.Rest } -> Hint.STUDY
            else -> Hint.WAIT
        }
    }

    private fun List<Plot>.with(i: Int, p: Plot) = toMutableList().also { it[i] = p }
    internal fun Map<Crop, Int>.plus(c: Crop, n: Int) = this + (c to (this[c] ?: 0) + n)
}
