package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.learn.Course
import angr.yaponskiyfarmer.core.learn.Pace
import angr.yaponskiyfarmer.core.learn.Strand
import angr.yaponskiyfarmer.core.learn.Task
import angr.yaponskiyfarmer.core.learn.WordState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A square of the field. [open] — the land is bought; [bed] — what is sown on it (null — nothing), [fine] — the fine sort;
 * [sownAt] — when it was sown (ms since 1970): it grows while the game is closed, too.
 */
@Serializable
data class Plot(val open: Boolean = false, val sownAt: Long? = null, val bed: Crop? = null, val fine: Boolean = false) {
    val seed: Seed? get() = bed?.let { Seed(it, fine) }
}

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
    /** Rounds and lessons finished — the seed of the next draw. See Course. */
    val rounds: Int = 0,
    // since 0.7
    /** Who plays: how to address them; empty — they haven't said. */
    val name: String = "",
    /** The language the player speaks: that of the game's texts. */
    val language: Language = Language.RU,
    // since 0.8
    /** The kanji learnt, by the sign: the same levels as the words'. */
    val kanji: Map<String, WordState> = emptyMap(),
    // since 0.8.1
    /** Has the player met the teacher? Before that there are no lessons, only the meeting (Lessons.hello). */
    val met: Boolean = false,
    /** When the last rain was. */
    val rainedAt: Long? = null,
    // since 0.8.2
    /** How many of the [bought] squares were paid for with petals; the rest — with coins. The two prices rise apart. */
    val boughtKoto: Int = 0,
    // since 0.9
    // since 0.9.1
    /** Cards in a round. */
    val cards: Int = Balance.CARDS,
    // since 0.9.2
    /** How many letters may be in play at once. */
    val letters: Int = Balance.PLAY_SIGNS,
    // since 0.9.3
    /** How much had been learnt when the last lesson was over (Course.units). */
    val lessonAt: Int = 0,
    // since 0.10
    /** The teachers speak aloud. */
    val aloud: Boolean = true,
    // since 0.11
    /** What the neighbours ask for. */
    val asks: Map<Neighbour, Ask> = emptyMap(),
    /** How many wishes have been made up — the seed of the next one. */
    val asksMade: Int = 0,
    // since 0.12
    /** The hearts each neighbour has given (in 0.11 — «trust»). */
    val hearts: Map<Neighbour, Int> = emptyMap(),
    /** The seeds bought and not sown yet, by Seed.key; a handful of rice comes with the farm. */
    val bag: Map<String, Int> = mapOf(Crop.RICE.name to Balance.START_PLOTS),
    /** What the village has told already: Chat.id. */
    val heard: Set<String> = emptySet(),
    // since 0.13
    /** What the family has got for petals, and which of the three: Style.id. */
    val treats: Map<Treat, String> = emptyMap(),
    // since 0.14
    /** The patterns of sentences, by Pattern.id: the same levels as the words'. Before that the sentences themselves were learnt. */
    val patterns: Map<String, WordState> = emptyMap(),
    /** The player's own number: who goes by which way through the letters, words and lessons (Ways). 0 — not drawn yet. */
    val seed: Int = 0,
) {
    fun pace(k: Strand): Pace = plan[k] ?: Pace.NORMAL
    fun learns(k: Strand): Boolean = pace(k) != Pace.OFF
    /** Another pace for a subject. The last one can't be switched off: null. */
    fun plan(k: Strand, p: Pace): Save? = copy(plan = plan + (k to p)).takeIf { s -> Strand.taught.any { s.learns(it) } }
    /** Only these subjects, as usual. */
    fun only(vararg k: Strand): Save = copy(plan = Strand.taught.associateWith { if (it in k) Pace.NORMAL else Pace.OFF })
    /** A round is over, or a [lesson]. */
    fun finished(lesson: Boolean): Save = copy(rounds = rounds + 1, lessonAt = if (lesson) Course.units(this) else lessonAt)

    /** The farm from the very beginning; everything learnt, the stories read and the choice of what to study stay. */
    fun newGame() = Save(words = words, signs = signs, lessons = lessons, wanted = wanted, off = off, read = read, script = script, plan = plan, rounds = rounds, name = name, language = language, kanji = kanji, patterns = patterns, seed = seed, cards = cards, letters = letters, lessonAt = lessonAt, aloud = aloud, met = met)
    /** As after the installation: only who plays stays, that is no progress. */
    fun wiped() = Save(name = name, language = language)

    /** Squares of land bought. */
    val bought: Int get() = plots.count { it.open } - Balance.START_PLOTS
    /** The next square — in petals or in coins. */
    val landKoto: Int get() = Balance.landKoto(boughtKoto)
    val landCoins: Int get() = Balance.landCoins((bought - boughtKoto).coerceAtLeast(0))
    fun has(c: Crop) = stock[c] ?: 0
    fun seeds(x: Seed) = bag[x.key] ?: 0
    fun beds(c: Crop) = plots.count { it.bed == c }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 16
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        /** null — the text is not a save (or not of this field's size). */
        fun fromJson(text: String): Save? =
            runCatching { json.decodeFromString(serializer(), renamed(text)) }.getOrNull()?.takeIf { it.plots.size == Field.SIZE * Field.SIZE }?.let { mend(it) }

        /** What a save before 0.11 calls by names that are gone: two crops that weren't Japanese enough, and customers who became neighbours (new orders are made up at once). */
        private fun renamed(text: String): String {
            val o = json.parseToJsonElement(text).jsonObject
            val version = o["version"]?.jsonPrimitive?.int ?: VERSION
            // 0.12: Natsu took the place of the priest, and the hearts he had given are hers now
            fun String.natsu() = replace("\"MORI\":", "\"NATSU\":")
            // 0.11: the wishes were priced in another way, they are made up anew; the trust became hearts
            if (version == 12) return JsonObject(o - "asks" - "trust" + listOfNotNull(o["trust"]?.let { "hearts" to it })).toString().natsu()
            if (version == 13) return text.natsu()
            if (version > 13) return text
            return JsonObject(o - "orders").toString().replace("\"EGGPLANT\"", "\"SOY\"").replace("\"CORN\"", "\"WASABI\"")
        }
        /** What the beds cost while they were built, 0.4…0.10. */
        private val BEDS = listOf(20, 40, 80, 130, 210, 340, 550)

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
            // 0.8 → 0.8.1: the two lessons and the first letters left «Первые шаги», meeting the teacher took their place; sowing and the note about the school are gone.
            // Everything counted in petals is five times more
            if (s.version < 6) s = lesson { it - (if (it > 0) 1 else 0) - (if (it > 2) 1 else 0) - (if (it > 9) 1 else 0) }.copy(version = 6, koto = s.koto * 5, met = s.lessons.isNotEmpty() || s.signs.isNotEmpty() || s.words.isNotEmpty() || s.kanji.isNotEmpty())
            // 0.8.1 → 0.8.2: how the land was paid for wasn't written down; half and half keeps both prices low
            if (s.version < 7) s = s.copy(version = 7, boughtKoto = (s.bought.coerceAtLeast(0) + 1) / 2)
            // 0.8.2 → 0.9: the signs have a way of their own (Ladder): what was level 1 is «traced» now, 2 — «with slips», 3 — «learnt»
            if (s.version < 8) {
                fun up(m: Map<String, WordState>) = m.mapValues { (_, w) -> if (w.level <= 3) w.copy(level = w.level + 1) else w }
                s = s.copy(version = 8, signs = up(s.signs), kanji = up(s.kanji))
            }
            // 0.9 → 0.9.1: nothing waits for its time any more, the fourth level is the last one
            if (s.version < 9) {
                fun top(m: Map<String, WordState>) = m.mapValues { (_, w) -> WordState(w.level.coerceIn(1, Balance.LEARNT)) }
                s = s.copy(version = 9, signs = top(s.signs), words = top(s.words), kanji = top(s.kanji))
            }
            // 0.9.2 → 0.9.3: the lesson about the order of strokes is gone; the way to the next lesson is counted from here
            if (s.version < 10) s = s.copy(version = 10, lessons = s.lessons - "strokes", lessonAt = Course.units(s))
            // 0.9.3 → 0.10: を waits for the lesson about the particle; begun before it, it goes away until then
            if (s.version < 11) s = s.copy(version = 11, signs = s.signs.filterNot { it.key == "を" && !it.value.learnt })
            // 0.10 → 0.11: one sows every time and pays for the seeds, not for the bed: the coins spent on beds come back. In the lesson sowing took the place of building
            if (s.version < 12) s = lesson { it }.copy(version = 12, coins = s.coins + if (old.version < 3) 0 else (s.plots.sumOf { p -> p.bed?.let { BEDS[it.ordinal] } ?: 0 } - Balance.START_PLOTS * BEDS[0]).coerceAtLeast(0))
            // 0.11 → 0.12: the seeds are bought first, that is a step of its own; the levels cost more hearts, but nobody goes down
            if (s.version < 13) s = lesson { if (it > Tutorial.Step.SHOP.ordinal) it + 1 else it }.copy(version = 13, hearts = s.hearts.mapValues { (_, n) -> maxOf(n, LEVELS_0_11.count { n >= it }.let { if (it == 0) 0 else Balance.LEVELS[it - 1] }) })
            // 0.12 → 0.12.1: Natsu instead of the priest, see renamed()
            if (s.version < 14) s = s.copy(version = 14)
            // 0.12 → 0.13: the neighbours want some petals, too; what they ask for now stays as it is
            if (s.version < 15) s = s.copy(version = 15)
            // 0.13 → 0.14: patterns instead of sentences; they were a part of grammar before, and as often as it they stay
            if (s.version < 16) s = s.copy(version = 16, plan = s.plan[Strand.GRAMMAR]?.let { s.plan + (Strand.PATTERNS to it) } ?: s.plan)
            return s
        }
        private val LEVELS_0_11 = listOf(40, 200, 700, 2000, 5000)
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

/** What a square is right now; what a tap on it does follows from this. BARE — ours, nothing sown. */
enum class Look { HOUSE, CLOSED, BARE, GROWING, RIPE }

/** The player's deeds. Each takes the save and returns a new one; null — not possible now. */
object Farm {
    fun look(s: Save, i: Int, now: Long): Look {
        val p = s.plots[i]
        return when {
            Field.isHouse(i) -> Look.HOUSE
            !p.open -> Look.CLOSED
            p.bed == null -> Look.BARE
            growth(s, p, now) >= 1f -> Look.RIPE
            else -> Look.GROWING
        }
    }

    /** How long it ripens for this player: Tanaka-san knows a way to hurry it. */
    fun growMs(s: Save, c: Crop): Long = c.growMs * (100 - Neighbours.gift(s, Neighbour.TANAKA)) / 100
    /** 0…1 */
    fun growth(s: Save, p: Plot, now: Long): Float = if (p.bed == null || p.sownAt == null) 0f else ((now - p.sownAt).toFloat() / growMs(s, p.bed)).coerceIn(0f, 1f)
    fun msLeft(s: Save, p: Plot, now: Long): Long = if (p.bed == null) 0 else growMs(s, p.bed).let { ((p.sownAt ?: now) + it - now).coerceIn(0, it) }

    /** The first squares are sown by the family before the player comes: they begin to grow when the game does. */
    fun grow(s: Save, now: Long): Save = if (s.plots.none { it.bed != null && it.sownAt == null }) s else s.copy(plots = s.plots.map { if (it.bed != null && it.sownAt == null) it.copy(sownAt = now) else it })

    /** Into the barn; the square is empty then. */
    fun harvest(s: Save, i: Int, now: Long): Save? {
        if (look(s, i, now) != Look.RIPE) return null
        val x = s.plots[i].seed!!
        return s.copy(plots = s.plots.with(i, Plot(open = true)), stock = s.stock.plus(x.crop, x.harvest), grown = s.grown.plus(x.crop, x.harvest), harvests = s.harvests + 1)
    }

    // ---------------------------------------------------------------- the seeds

    /** What may be sown now: the missions open new crops. */
    fun known(s: Save): List<Crop> = listOf(Crop.RICE) + Missions.all.take(s.missions).map { it.opens }

    /** Into the bag; sowing is another thing. */
    fun buySeeds(s: Save, x: Seed, n: Int): Save? =
        if (n < 1 || x.crop !in known(s) || (x.fine && x.crop !in Balance.FINE_CROPS) || s.coins < x.coins * n || s.koto < x.koto * n) null
        else s.copy(coins = s.coins - x.coins * n, koto = s.koto - x.koto * n, bag = s.bag + (x.key to s.seeds(x) + n))

    /** No coins and not a seed left: grandma gives a handful of rice, or there would be no way on. */
    fun poor(s: Save) = s.coins < Seed(Crop.RICE).coins && s.bag.values.sum() == 0
    fun handful(s: Save): Save? = if (!poor(s)) null else s.copy(bag = mapOf(Seed(Crop.RICE).key to Balance.START_PLOTS))

    /** From the bag into the ground. */
    fun sow(s: Save, i: Int, x: Seed, now: Long): Save? {
        val p = s.plots[i]
        if (Field.isHouse(i) || !p.open || p.bed != null || s.seeds(x) < 1) return null
        val left = s.seeds(x) - 1
        return s.copy(bag = if (left == 0) s.bag - x.key else s.bag + (x.key to left), plots = s.plots.with(i, Plot(open = true, sownAt = now, bed = x.crop, fine = x.fine)))
    }
    /** What is in the bag, in the order of the crops. */
    fun bag(s: Save): List<Seed> = Crop.entries.flatMap { listOf(Seed(it), Seed(it, true)) }.filter { s.seeds(it) > 0 }
    /** Dug over: what grew there is gone, something else may be sown. */
    fun clear(s: Save, i: Int): Save? = if (s.plots[i].bed == null) null else s.copy(plots = s.plots.with(i, Plot(open = true)))

    /** Coins the whole field gives in a minute: the measure for the prizes. Empty squares count as rice. */
    fun minute(s: Save): Double = s.plots.filter { it.open }.sumOf { (it.bed ?: Crop.RICE).minute }

    // ---------------------------------------------------------------- the land

    fun landWithKoto(s: Save, i: Int): Save? {
        val price = s.landKoto
        return if (Field.isHouse(i) || s.plots[i].open || s.koto < price) null else s.copy(koto = s.koto - price, boughtKoto = s.boughtKoto + 1, plots = s.plots.with(i, Plot(open = true)))
    }

    fun landWithCoins(s: Save, i: Int): Save? {
        val price = s.landCoins
        return if (Field.isHouse(i) || s.plots[i].open || s.coins < price) null else s.copy(coins = s.coins - price, plots = s.plots.with(i, Plot(open = true)))
    }

    // ---------------------------------------------------------------- the rain

    fun growing(s: Save, now: Long) = s.plots.indices.count { look(s, it, now) == Look.GROWING }

    /** How long the sky needs until the next rain. A clock put back doesn't make it longer. */
    fun rainWait(s: Save, now: Long): Long = ((s.rainedAt ?: Long.MIN_VALUE / 2) + Balance.RAIN_WAIT_MS - now).let { if (it in 1..Balance.RAIN_WAIT_MS) it else 0 }
    /** All that grows gets ripe sooner by [Balance.RAIN_MS]. */
    fun rain(s: Save, now: Long): Save? {
        if (s.koto < Balance.RAIN_KOTO || growing(s, now) == 0 || rainWait(s, now) > 0) return null
        return s.copy(koto = s.koto - Balance.RAIN_KOTO, rains = s.rains + 1, rainedAt = now, plots = s.plots.map { p -> if (p.sownAt == null) p else p.copy(sownAt = p.sownAt - Balance.RAIN_MS) })
    }

    /** One square gets ripe at once: a whim, and it costs more than the rain would. */
    fun hurry(s: Save, i: Int, now: Long): Save? {
        if (look(s, i, now) != Look.GROWING) return null
        val p = s.plots[i]; val price = Balance.hurryKoto(msLeft(s, p, now))
        return if (s.koto < price) null else s.copy(koto = s.koto - price, plots = s.plots.with(i, p.copy(sownAt = now - growMs(s, p.bed!!))))
    }

    // ---------------------------------------------------------------- grandma

    /** TREAT — there are petals enough for what the mission waits for; SAVE — it is the petals that are missing. */
    enum class Hint { HARVEST, MISSION, ORDER, SOW, SHOP, TREAT, SAVE, OPEN, STUDY, WAIT }

    fun hint(s: Save, now: Long): Hint {
        val looks = s.plots.indices.map { look(s, it, now) }
        return when {
            Look.RIPE in looks -> Hint.HARVEST
            Missions.done(s) -> Hint.MISSION
            Look.BARE in looks -> if (s.bag.values.sum() > 0) Hint.SOW else Hint.SHOP
            (s.orders + s.asks.values).any { Orders.ready(s, it, now) } -> Hint.ORDER
            s.signs.isEmpty() -> Hint.STUDY
            Treats.due(s).firstOrNull()?.let { s.koto >= it.koto } == true -> Hint.TREAT
            Missions.full(s) -> Hint.SAVE
            Look.CLOSED in looks && (s.koto >= s.landKoto || s.coins >= s.landCoins) -> Hint.OPEN
            s.koto < Balance.RAIN_KOTO || Course.next(s) != Task.Rest -> Hint.STUDY
            else -> Hint.WAIT
        }
    }

    private fun List<Plot>.with(i: Int, p: Plot) = toMutableList().also { it[i] = p }
    internal fun Map<Crop, Int>.plus(c: Crop, n: Int) = this + (c to (this[c] ?: 0) + n)
}
