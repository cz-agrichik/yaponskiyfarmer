package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.*
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The balancer: a player made of code plays the real rules (Farm, Orders, Neighbours, Round) minute by minute, and the prices are judged by what
 * comes of it. Run it — the green arrow at main() below or the Gradle task core → verification → balance — and docs/balance-report.md is written anew. The prices themselves are in Balance.kt.
 */
object Balancer {
    // ---------------------------------------------------------------- the player: these are guesses about people, everything else follows from the rules
    const val CARDS_MIN = 2          // a round of ten cards takes so long; the farm waits meanwhile…
    const val FARM_MIN = 2           // …and then so many minutes on the farm
    private var tick = 60            // seconds: how often the player looks round
    private var ragged = 0           // a round and a stay on the farm may be so many seconds shorter or longer
    /** By a finer clock: where some seconds of waiting are judged, they would be lost between the minutes. */
    private fun <T> closely(body: () -> T): T = trying({ tick = 5; ragged = 60 }, { tick = 60; ragged = 0 }, body)
    val RIGHT = 7 to 8               // seven answers of eight are right
    const val MOST = 60 * 40         // whoever isn't through in forty hours never will be
    private const val CYCLE = CARDS_MIN + FARM_MIN

    /** What the petals are spent on, the first thing first. */
    enum class Use { RAIN, FINE, LAND, /** not to wait for the next order or wish */ CALL }
    /** [uses] empty — a player who doesn't learn. [wise] — looks where a petal brings more coins now, land or seeds. [friends] — carries what the neighbours ask for. [every] — takes the cards only so many times out of that many. */
    class Way(val name: String, val uses: List<Use>, val wise: Boolean = false, val friends: Boolean = true, val every: Int = 1)
    val NONE = Way("без карточек", emptyList())
    val PLAIN = Way("дождь и земля, сорт не покупает", listOf(Use.RAIN, Use.LAND))
    val MAIN = Way("с расчётом: дождь, а остаток туда, где лепесток сейчас дороже", listOf(Use.RAIN, Use.FINE, Use.LAND), wise = true)
    val GREEDY = Way("всё в сортовые семена", listOf(Use.FINE, Use.RAIN, Use.LAND))
    val LAZY = Way("с расчётом, но карточки через раз", MAIN.uses, wise = true, every = 2)
    val HASTY = Way("сперва не ждать заказов, остальное с расчётом", listOf(Use.CALL) + MAIN.uses, wise = true)
    val WAYS = listOf(NONE, Way("только земля", listOf(Use.LAND)), PLAIN, MAIN, GREEDY, LAZY)

    /** What the cards bring, round after round: played by the real course, for each game by another player. */
    private val purses = HashMap<Int, List<Int>>()
    val petals: List<Int> get() = petals(0)
    fun petals(game: Int): List<Int> = purses.getOrPut(game % GAMES) {
        var s = Save(met = true, tutorial = Tutorial.OVER, seed = game % GAMES + 1); val rnd = Random(5 + game % GAMES); val out = ArrayList<Int>()
        while (out.size < 150) when (val t = Course.next(s)) {
            is Task.Talk -> { s = s.copy(lessons = s.lessons + t.lesson.id).finished(lesson = true); out += Balance.KOTO_LESSON }
            is Task.Mix -> {
                val r = Round(s, t.subjects, rnd)
                while (r.card != null) { if (!r.card!!.look) r.answer(rnd.nextInt(RIGHT.second) < RIGHT.first, 0); r.next(0) }
                s = r.into(s).finished(lesson = false); out += r.earned
            }
            Task.Rest -> out += 0
        }
        out
    }

    /** How things stand at a minute of the game. */
    class Point(val min: Int, val s: Save, val earned: Int, val seeds: Int, val petals: Int, val rains: Int, val fine: Int, val treats: Int, val asked: Int, val called: Int)
    /** An order from the town that was delivered: how many crops, what it paid against the plain price, how many minutes it hung on the board. */
    class Sold(val kinds: Int, val pays: Double, val hung: Double)
    class Run(val way: Way, val points: List<Point>, val land: Int?, val missions: List<Int>, val levels: Map<Neighbour, List<Int>>, val sold: List<Sold>) {
        fun at(min: Int) = points[min.coerceAtMost(points.size - 1)]
        val all: Int? get() = missions.getOrNull(Missions.all.size - 1)
        /** All the land is bought and all the crops are open. */
        val end: Int? get() = if (land == null || all == null) null else maxOf(land, all!!)
    }

    /** [game] — which of the possible games: the orders come differently in each. [hearts] — friends from the start: what a level gives is judged by it. */
    fun play(way: Way, until: Int? = null, game: Int = 0, hearts: Map<Neighbour, Int> = emptyMap()): Run {
        val clock = Random(game * 31 + 7)
        var s = Farm.grow(Orders.fill(Save(met = true, tutorial = Tutorial.OVER, koto = Balance.KOTO_HELLO, ordersMade = game * 1000, asksMade = game * 1000, hearts = hearts)), 0)
        val points = ArrayList<Point>(); val missions = ArrayList<Int>(); val levels = Neighbour.entries.associateWith { ArrayList<Int>() }; val sold = ArrayList<Sold>()
        var land: Int? = null; var earned = 0; var seeds = 0; var petals = 0; var rains = 0; var fine = 0; var treats = 0; var asked = 0; var called = 0
        var min = 0; var sec = 0; var round = 0; var cards = true; var turn = 0      // turn — when the cards give way to the farm or the other way round
        fun lasts(min: Int) = (min * 60 + clock.nextInt(-ragged, ragged + 1)) / tick * tick
        turn = lasts(CARDS_MIN)
        while (if (until != null) min <= until else min < MOST && (land == null || missions.size < Missions.all.size)) {
            val now = sec * 1000L; val came = sec >= turn && cards      // the round is over, here are its petals
            if (sec >= turn) { cards = !cards; turn = sec + lasts(if (cards) CARDS_MIN else FARM_MIN) }
            fun order(c: Crop?): List<Use> = if (!way.wise || c == null) way.uses else if (landRate(s) > fineRate(c) && s.plots.any { !it.open }) way.uses.filter { it != Use.FINE && it != Use.LAND }.let { l -> if (Use.CALL in l && l.last() == Use.CALL) l.dropLast(1) + Use.LAND + Use.FINE + Use.CALL else l + Use.LAND + Use.FINE } else way.uses
            fun left(use: Use, c: Crop? = null) = order(c).takeWhile { it != use }.sumOf { when (it) { Use.RAIN -> Balance.RAIN_KOTO * FARM_MIN; Use.LAND -> if (s.plots.any { p -> !p.open }) s.landKoto else 0; Use.FINE, Use.CALL -> 0 } }
            // what the mission waits for: from the middle of the way to it petals are kept for that, and when only that is missing — even from the rain and from the friends
            fun price() = Treats.due(s).firstOrNull()?.koto ?: 0
            fun half() = Missions.now(s)?.let { Missions.grown(s) * 2 >= it.amount } == true
            fun kept() = if (half()) price() else 0
            fun last() = if (Missions.full(s)) price() else 0
            fun gather() {
                for (i in s.plots.indices) Farm.harvest(s, i, now)?.let { s = it }
                while (true) {
                    val was = s.coins
                    s = s.orders.indices.firstOrNull { Orders.ready(s, s.orders[it], now) }?.let { val o = s.orders[it]; sold += Sold(o.goods.size, o.coins / Orders.plain(o.goods), (now - o.from) / 60_000.0); Orders.deliver(s, it, now) }
                        ?: (if (way.friends) s.asks.keys.firstOrNull { Orders.ready(s, s.asks.getValue(it), now) && s.koto - s.asks.getValue(it).koto >= last() }?.let { asked += s.asks.getValue(it).koto; Neighbours.deliver(s, it, now) } else null) ?: break
                    earned += s.coins - was
                }
                while (true) {
                    while (way.uses.isNotEmpty()) { val t = Treats.due(s).firstOrNull()?.takeIf { half() || s.koto >= it.koto * 2 } ?: break; s = Treats.buy(s, Treats.page(t).styles[game % 3]) ?: break; treats += t.koto }
                    s = Orders.fill(Missions.take(s) ?: break); missions += min
                }
                for (n in Neighbour.entries) while (levels.getValue(n).size < Neighbours.level(s, n)) levels.getValue(n) += min
            }
            fun sow() {
                for (i in s.plots.indices) if (Farm.look(s, i, now) == Look.BARE) {
                    val known = Farm.known(s).reversed()
                    val want = known.filter { Orders.lacks(s, it, now) > 0 }.maxByOrNull { Orders.lacks(s, it, now) * it.price } ?: Missions.now(s)?.crop ?: known.first()
                    for (c in listOf(want) + known) {
                        val best = Seed(c, true)
                        val x = if (Use.FINE in way.uses && c in Balance.FINE_CROPS && s.koto >= best.koto + left(Use.FINE, c) + kept()) best else Seed(c)
                        val was = s.coins; if (s.seeds(x) == 0) s = Farm.buySeeds(s, x, 1) ?: Farm.handful(s) ?: continue
                        s = Farm.sow(s, i, x, now) ?: Farm.sow(s, i, Seed(Crop.RICE), now)!!
                        seeds += was - s.coins; if (x.fine) fine++; break
                    }
                }
            }
            if (!cards) {
                if (came && way.uses.isNotEmpty() && sec / 60 / CYCLE % way.every == 0) petals(game).getOrElse(round++) { 0 }.let { s = s.copy(koto = s.koto + it); petals += it }
                gather(); sow()
                if (Use.RAIN in way.uses && s.koto >= Balance.RAIN_KOTO + left(Use.RAIN) + last()) Farm.rain(s, now)?.let { s = it; rains++; gather(); sow() }
                while (true) {
                    val i = s.plots.indices.firstOrNull { Farm.look(s, it, now) == Look.CLOSED } ?: break
                    val purse = (Farm.minute(s) * 3 * Balance.SEED / 100).roundToInt()      // the coins for the next seeds stay
                    val dear = way.wise && Balance.FINE_CROPS.filter { it in Farm.known(s) }.all { landRate(s) <= fineRate(it) }   // petals bring more as seeds
                    s = (if (Use.LAND in way.uses && !dear && s.koto >= s.landKoto + kept() + Balance.RAIN_KOTO * (if (Use.RAIN in way.uses) FARM_MIN else 0)) Farm.landWithKoto(s, i) else if (s.coins >= s.landCoins + purse) Farm.landWithCoins(s, i) else null) ?: break
                    sow()
                }
            }
            // there is enough in the barn for an order, but nobody asks: so somebody is asked
            if (!cards && Use.CALL in way.uses) while (s.stock.entries.sumOf { (c, n) -> n * c.price } > s.orders.map { Orders.plain(it.goods) }.average()) {
                val free = s.koto - left(Use.CALL) - kept()
                val x = s.orders.indices.filter { s.orders[it].from > now }.minByOrNull { s.orders[it].from }?.takeIf { Balance.callKoto(s.orders[it].from - now) <= free }?.let { Orders.call(s, it, now) }
                    ?: (if (way.friends) s.asks.entries.filter { it.value.from > now }.minByOrNull { it.value.from }?.takeIf { Balance.callKoto(it.value.from - now) <= free }?.let { Neighbours.call(s, it.key, now) } else null) ?: break
                called += s.koto - x.koto; s = x; gather(); sow()
            }
            if (land == null && s.plots.indices.all { Field.isHouse(it) || s.plots[it].open }) land = min
            if (sec % 60 == 0) points += Point(min, s, earned, seeds, petals, rains, fine, treats, asked, called)
            sec += tick; min = sec / 60
        }
        return Run(way, points, land, missions, levels, sold)
    }

    /** Several games one after another; what is said about them is the middle. */
    class Games(val way: Way) {
        val runs = List(GAMES) { play(way, game = it) }
        private fun mid(of: (Run) -> Int): Int = runs.map(of).sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
        private fun middle(of: (Run) -> Int?): Int? = mid { of(it) ?: MOST }.takeIf { it < MOST }
        val land get() = middle { it.land }; val all get() = middle { it.all }; val end get() = middle { it.end }
        fun mission(k: Int) = middle { it.missions.getOrNull(k) }
        /** Coins earned in the first [min] minutes. */
        fun earned(min: Int) = mid { r -> if (min < r.points.size) r.at(min).earned else play(way, min, runs.indexOf(r)).at(min).earned }
    }
    const val GAMES = 12
    private const val CLOSELY = "Здесь бот смотрит на ферму каждые пять секунд, а раунды у него то короче, то длиннее на минуту: иначе такую разницу не видно."
    private const val GIFT_GAMES = 40     // to tell a few per cent from chance
    private val PRICES = listOf(listOf(3, 6, 11), listOf(4, 5, 5), listOf(3, 5, 8), listOf(3, 4, 6), listOf(2, 4, 7), listOf(2, 4, 5), listOf(2, 3, 5), listOf(2, 3, 4), listOf(1, 2, 4), listOf(1, 1, 2))

    // ---------------------------------------------------------------- the report

    private fun Double.f(n: Int = 1) = String.format(Locale.ROOT, "%.${n}f", this).replace('.', ',')
    fun time(min: Int?) = if (min == null) "—" else "${min / 60}:${(min % 60).toString().padStart(2, '0')}"
    private fun table(head: List<String>, rows: List<List<String>>) = (listOf(head, head.map { "---" }) + rows).joinToString("\n", postfix = "\n") { "| " + it.joinToString(" | ") + " |" }

    /** Coins a petal turns into when the rain falls on the whole field. */
    fun rainRate(s: Save) = Farm.minute(s) * Balance.RAIN_MS / 60_000 / Balance.RAIN_KOTO
    /** …when a square is sown with the fine sort. */
    fun fineRate(c: Crop) = c.worth * (Balance.FINE - 1) / Seed(c, true).koto
    /** …when a square is bought with petals and not with coins. */
    fun landRate(s: Save) = s.landCoins / s.landKoto.toDouble()

    private inline fun <T> trying(set: () -> Unit, back: () -> Unit, body: () -> T): T { set(); try { return body() } finally { back() } }
    fun <T> fineKoto(x: List<Int>, body: () -> T): T { val was = Balance.FINE_KOTO; return trying({ Balance.FINE_KOTO = was.keys.zip(x).toMap() }, { Balance.FINE_KOTO = was }, body) }
    fun <T> treatKoto(x: List<Int>, body: () -> T): T { val was = Balance.TREAT_KOTO; return trying({ Balance.TREAT_KOTO = was.keys.zip(x).toMap() }, { Balance.TREAT_KOTO = was }, body) }
    fun <T> askKoto(x: Pair<Int, Int>, body: () -> T): T { val was = Balance.ASK_KOTO; return trying({ Balance.ASK_KOTO = x }, { Balance.ASK_KOTO = was }, body) }
    fun <T> callKoto(x: Int, body: () -> T): T { val was = Balance.CALL_KOTO; return trying({ Balance.CALL_KOTO = x }, { Balance.CALL_KOTO = was }, body) }
    fun <T> seedPart(x: Int, body: () -> T): T { val was = Balance.SEED; return trying({ Balance.SEED = x }, { Balance.SEED = was }, body) }

    fun <T> waits(order: Int?, ask: Int?, body: () -> T): T { val a = Balance.ORDER_WAIT_MS; val b = Balance.ASK_WAIT_MS; return trying({ order?.let { Balance.ORDER_WAIT_MS = it * 60_000L }; ask?.let { Balance.ASK_WAIT_MS = it * 60_000L } }, { Balance.ORDER_WAIT_MS = a; Balance.ASK_WAIT_MS = b }, body) }

    fun report(): String = buildString {
        val was = Balance.FINE_KOTO.values.toList(); val was0 = Balance.ORDER_WAIT_MS; val was1 = Balance.ASK_WAIT_MS
        fun mark(x: Int, on: Boolean) = if (on) "**$x**" else "$x"
        val main = play(MAIN); val end = main.end ?: MOST
        appendLine("# Отчёт балансера\n\nПишет его программа `core/src/test/…/Balancer.kt` (зелёная стрелка у `main` или задача Gradle `core → verification → balance`), руками не править. Правила — в `BALANCE.md`, сами числа — в `Balance.kt`.\n")
        appendLine("## 1. Допущения\n\nИграет бот, по настоящим правилам и с настоящими карточками. Про человека угаданы три числа, остальное следует из правил:\n")
        appendLine("- раунд — $CARDS_MIN минуты, потом $FARM_MIN минуты на ферме, и так по кругу;\n- верных ответов ${RIGHT.first} из ${RIGHT.second};\n- бот сеет то, чего не хватает заказам, а если всего хватает — то, что просит миссия.\n")
        appendLine("Лепестков за раунд в среднем: ${petals.take(75).average().roundToInt()}.\n")

        appendLine("## 2. Растения и семена\n\nМинута участка с рисом = ${Balance.MINUTE.f(0)} монеты, у каждого следующего растения на ${Balance.CROP_UP}% больше. Семена = ${Balance.SEED}% урожая.\n")
        appendLine(table(listOf("Растение", "Минут", "Монет в минуту", "Урожай, монет", "Штук", "Цена штуки", "Семена", "Чистыми"), Crop.entries.map { c ->
            listOf(c.ru.what, "${c.growMs / 60_000}", c.minute.f(2), c.worth.f(), "${c.harvest}", c.price.f(), "${Seed(c).coins}", (c.worth - Seed(c).coins).f()) }))

        appendLine("## 3. Ожидаемая ферма\n\nБот тратит лепестки так: ${MAIN.name}. Вся земля — ${time(main.land)}, все растения — ${time(main.all)}.\n")
        appendLine(table(listOf("Время", "Участков", "Миссий", "Монет в минуту", "из них на семена", "Лепестков в минуту", "Дождей", "Сортовых посевов", "Дружба: Танака, Кэнта, Нацу"), marks(end).map { t ->
            val p = main.at(t); val q = main.at((t - 30).coerceAtLeast(0)); val span = (p.min - q.min).coerceAtLeast(1).toDouble()
            listOf(time(t), "${p.s.plots.count { it.open }}", "${p.s.missions}", ((p.earned - q.earned) / span).f(), ((p.seeds - q.seeds) / span).f(), ((p.petals - q.petals) / span).f(), "${p.rains}", "${p.fine}", Neighbour.entries.joinToString(", ") { "${Neighbours.level(p.s, it)}" }) }))

        appendLine("## 4. Сколько стоит лепесток\n\nСколько монет приносит один лепесток, если потратить его на дождь, на землю (сколько монет сберегли) или на сортовые семена.\n")
        appendLine(table(listOf("Время", "Дождь", "Земля") + Balance.FINE_CROPS.map { "Сорт: ${it.ru.what}" }, marks(end).map { t -> val p = main.at(t).s; listOf(time(t), rainRate(p).f(), if (p.plots.indices.any { !Field.isHouse(it) && !p.plots[it].open }) landRate(p).f() else "—") + Balance.FINE_CROPS.map { if (it in Farm.known(p)) fineRate(it).f() else "—" } }))
        appendLine("Сортовые семена дают втрое больше, то есть прибавляют ещё ${Balance.FINE - 1} урожая:\n")
        appendLine(table(listOf("Сорт", "Урожай, монет", "Прибавка", "Лепестков", "Монет за лепесток"), Balance.FINE_CROPS.map { c -> listOf(Seed(c, true).ru, c.worth.f(), "+${(c.worth * (Balance.FINE - 1)).f()}", "**${Seed(c, true).koto}**", fineRate(c).f()) }))

        appendLine("## 5. Почему такая цена сортовых семян\n\nТа же игра при разных ценах, каждая строка — середина из $GAMES игр. «С расчётом» — бот тратит на семена, пока лепесток приносит там больше, чем сберегает на земле. «Всё в семена» — ни о чём не думает: по нему видно, не ловушка ли эта цена.\n")
        val without = Games(PLAIN)
        fun better(a: Int, b: Int) = ((a / b.toDouble() - 1) * 100).roundToInt().let { if (it > 0) "+$it%" else "$it%" }
        appendLine(table(listOf("Рис, дайкон, клубника, лепестков", "Монет за полчаса", "за час", "за 2 часа", "Вся игра", "Всё в семена: вся игра"), listOf(listOf("сорта нет", "${without.earned(30)}", "${without.earned(60)}", "${without.earned(120)}", time(without.end), "—")) + PRICES.map { x -> fineKoto(x) {
            val a = Games(MAIN); val b = Games(GREEDY)
            fun coins(min: Int) = a.earned(min).let { "$it (${better(it, without.earned(min))})" }
            fun long(g: Games) = g.end?.let { "${time(it)} (${better(it, without.end!!)})" } ?: "—"
            listOf(x.joinToString(", ").let { if (x == was) "**$it**" else it }, coins(30), coins(60), coins(120), long(a), long(b)) } }))

        appendLine("## 6. На что тратить лепестки\n")
        appendLine(table(listOf("Путь", "Вся земля", "Все растения", "Монет за 2 часа"), WAYS.map { w -> val g = Games(w); listOf(w.name, time(g.land), time(g.all), "${g.earned(120)}") }))

        appendLine("## 7. Семена за монеты и миссии\n\nТа же игра при другой доле семян.\n")
        appendLine(table(listOf("Семена, % урожая", "Вся земля", "Все растения"), listOf(0, 10, 20, 30, 40).map { x -> seedPart(x) { val g = Games(MAIN); listOf("$x", time(g.land), time(g.all)) } }))
        appendLine("Когда открываются растения:\n")
        val g = Games(MAIN)
        appendLine(table(listOf("Миссия", "Готова к", "Заняла"), Missions.all.mapIndexed { k, x -> listOf("${x.amount} ${x.crop.ru.many} → ${x.opens.ru.what}", time(g.mission(k)), time(g.mission(k)?.let { it - (if (k == 0) 0 else g.mission(k - 1)!!) })) }))

        appendLine("## 8. Покупки для семьи\n\nБез них миссия не закроется, а платят за них только лепестками. Все лепестки, с начала игры до последнего растения:\n")
        val spent = g.runs.map { it.at(it.all ?: MOST) }; fun share(of: (Point) -> Int) = spent.map { of(it) * 100.0 / it.petals }.average().roundToInt()
        appendLine(table(listOf("Куда", "Доля"), listOf(listOf("покупки", "${share { it.treats }}%"), listOf("просьбы друзей", "${share { it.asked }}%"), listOf("дождь", "${share { it.rains * Balance.RAIN_KOTO }}%"), listOf("земля, сорта и остаток", "${100 - share { it.treats + it.asked + it.rains * Balance.RAIN_KOTO }}%"))))
        val round = petals.take(75).average()
        appendLine(table(listOf("Миссия", "Покупка", "Лепестков", "Раундов на неё"), Missions.all.filter { it.treat != null }.map { listOf(it.crop.ru.what, Treats.page(it.treat!!).title, "**${it.treat!!.koto}**", (it.treat!!.koto / round).f()) }))
        appendLine("Та же игра при других ценах. Сколько минут занимает каждая миссия, начиная со второй; «через раз» — тот же бот, но карточки он берёт вдвое реже.\n")
        fun steps(g: Games) = Missions.all.indices.map { g.mission(it) }.let { m -> m.indices.drop(1).joinToString(", ") { k -> m[k]?.let { "${it - m[k - 1]!!}" } ?: "—" } }
        val prices = Balance.TREAT_KOTO.values.toList()
        appendLine(table(listOf("Лепестков", "Все растения", "Минут на миссии", "Вся игра", "Карточки через раз: все растения"), listOf(0, 20, 30, 40, 50, 60, 80).map { x -> val l = List(4) { x * (it + 1) }; treatKoto(l) { val a = Games(MAIN); listOf(l.joinToString(", ").let { if (l == prices) "**$it**" else it }, time(a.all), steps(a), time(a.end), time(Games(LAZY).all)) } }))
        appendLine("Просьба друга берёт столько лепестков, сколько грядок нужно под урожай, и ещё один. Та же игра при другом правиле, для сравнения — без друзей вовсе:\n")
        val asked = Balance.ASK_KOTO
        fun friends(name: String, w: Way) = Games(w).let { listOf(name, time(it.all), time(it.end), "${it.earned(240)}", "${it.runs.map { r -> r.points.last().let { p -> p.asked * 100.0 / p.petals } }.average().roundToInt()}%") }
        appendLine(table(listOf("Лепестков за просьбу", "Все растения", "Вся игра", "Монет за 4 часа", "Лепестков друзьям"), listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1, 3 to 1, 5 to 0).map { x -> askKoto(x) { friends((if (x.second == 0) "${x.first}" else if (x.first == 0) "по числу грядок" else "грядки + ${x.first}").let { if (x == asked) "**$it**" else it }, MAIN) } } + listOf(friends("без друзей", Way("без друзей", MAIN.uses, wise = true, friends = false)))))

        appendLine("## 9. Друзья\n\nОдно сердечко стоит одну монету. Просьба приносит монетами и сердечками вместе 100–${100 + Balance.ASK_UP}% обычной цены урожая, из них монетами ${(Balance.ASK_PAYS.first * 100).roundToInt()}–${(Balance.ASK_PAYS.second * 100).roundToInt()}% цены, остальное сердечками. Кроме урожая, просьба берёт немного лепестков (раздел 8). Каждый уровень дружбы у Танаки и Кэнты — ${Balance.LEVEL}% насовсем, у Нацу — ${Balance.LEVEL_WAIT}%.\n")
        val long = List(GAMES) { play(MAIN, 900, it) }
        fun reached(n: Neighbour, k: Int) = long.map { it.levels.getValue(n).getOrNull(k) ?: 901 }.sorted()[GAMES / 2].takeIf { it <= 900 }
        appendLine(table(listOf("Уровень", "Сердечек всего") + Neighbour.entries.map { person(it) }, Balance.LEVELS.indices.map { k -> listOf("${k + 1}", "${Balance.LEVELS[k]}") + Neighbour.entries.map { time(reached(it, k)) } }))
        appendLine("Окупаемость: за сколько прибавка в ${Balance.LEVEL}% вернёт отданное за этот уровень, при доходе фермы в тот момент.\n")
        appendLine(table(listOf("Уровень", "Сердечек за него", "Доход фермы в минуту", "Прибавка в минуту", "Окупится за"), Balance.LEVELS.indices.map { k ->
            val gave = Balance.LEVELS[k] - (if (k == 0) 0 else Balance.LEVELS[k - 1]); val t = reached(Neighbour.TANAKA, k)
            if (t == null) listOf("${k + 1}", "$gave", "—", "—", "—") else { val from = (t - 30).coerceAtLeast(0); val inc = long.map { (it.at(t).earned - it.at(from).earned) / (t - from).coerceAtLeast(1).toDouble() }.average(); val plus = inc * Balance.LEVEL / 100; listOf("${k + 1}", "$gave", inc.f(), plus.f(), time((gave / plus).roundToInt())) } }))
        appendLine("Что даёт один друг: насколько больше монет приносит ферма за эти часы, если дружить только с ним и с самого начала. Нацу сокращает ожидание, а не поднимает цену, поэтому её процент подобран так, чтобы она стоила остальных. $CLOSELY\n")
        val alone = Way("один друг", MAIN.uses, wise = true, friends = false); val hours = listOf(0 to 60, 60 to 180, 180 to 300, 300 to 480)
        fun coins(h: Map<Neighbour, Int>): List<Double> { val r = List(GIFT_GAMES) { play(alone, hours.last().second, it, h) }; return hours.map { (a, b) -> r.map { it.at(b).earned - it.at(a).earned }.average() } }
        val was2 = Balance.LEVEL_WAIT
        closely {
        val nobody = coins(emptyMap())
        fun friend(n: Neighbour, k: Int, name: String) = listOf(name, "$k") + coins(mapOf(n to Balance.LEVELS[k - 1])).mapIndexed { i, x -> ((x / nobody[i] - 1) * 100).roundToInt().let { if (it > 0) "+$it%" else "$it%" } }
        appendLine(table(listOf("Друг", "Уровень") + hours.map { (a, b) -> "${time(a)}–${time(b)}" },
            listOf(Neighbour.TANAKA, Neighbour.KENTA).flatMap { n -> listOf(3, 5).map { k -> friend(n, k, "${person(n)}, ${Balance.LEVEL}%") } } +
            listOf(5, 10, 15, 20).flatMap { x -> Balance.LEVEL_WAIT = x; try { listOf(3, 5).map { k -> friend(Neighbour.NATSU, k, "Нацу, $x%").let { if (x == was2) listOf("**${it[0]}**") + it.drop(1) else it } } } finally { Balance.LEVEL_WAIT = was2 } }))
        }
        closely { appendLine("Без друзей вся игра идёт ${time(Games(Way("без друзей", MAIN.uses, wise = true, friends = false)).end)}, с ними — ${time(Games(MAIN).end)}.\n") }

        val sold = g.runs.flatMap { it.sold }
        appendLine("## 10. Заказы из города\n\nОдно растение, два или три; каждое открытое растение попадает в заказ с равной вероятностью. Что из этого вышло у бота:\n")
        appendLine(table(listOf("Растений", "Шанс", "Платят, % цены", "Доля отданных", "Заплатили в среднем", "Провисел на доске, мин"), Balance.ORDER_KINDS.mapIndexed { i, k -> val x = sold.filter { it.kinds == i + 1 }
            listOf("${i + 1}", "${(k.chance * 100.0 / Balance.ORDER_KINDS.sumOf { it.chance }).roundToInt()}%", "${k.pays.first}–${k.pays.last}", "${(x.size * 100.0 / sold.size).roundToInt()}%", "${(x.map { it.pays }.average() * 100).roundToInt()}%", x.map { it.hung }.average().f()) }))
        appendLine("Заплатили больше, чем в столбце «Платят», из-за дружбы с Кэнтой. Одиночных отдано больше их шанса: пока растений одно-два, другим взяться неоткуда, да и собрать их быстрее.\n")
        appendLine("Заказ за деньги приходит через ${Balance.ORDER_WAIT_MS / 60_000} мин после прошлого, просьба друга — через ${Balance.ASK_WAIT_MS / 60_000}. Та же игра при других сроках. $CLOSELY\n")
        appendLine(table(listOf("Заказ, мин", "Вся игра", "Монет за час", "за 2 часа"), listOf(0, 1, 2, 3, 4, 5, 8).map { x -> waits(x, null) { closely { val w = Games(MAIN); listOf(mark(x, Balance.ORDER_WAIT_MS == was0), time(w.end), "${w.earned(60)}", "${w.earned(120)}") } } }))
        appendLine(table(listOf("Просьба, мин") + Balance.LEVELS.indices.map { "Танака: уровень ${it + 1}" }, listOf(0, 5, 10, 15, 20, 30).map { x -> waits(null, x) { val w = List(5) { play(MAIN, 900, it) }; listOf(mark(x, Balance.ASK_WAIT_MS == was1)) + Balance.LEVELS.indices.map { k -> time(w.map { it.levels.getValue(Neighbour.TANAKA).getOrNull(k) ?: 901 }.sorted()[2].takeIf { it <= 900 }) } } }))

        appendLine("## 11. Не ждать\n\nЗа лепестки участок дозреет сразу, а заказ или просьба придут сразу. Платят за каждую минуту, которую иначе пришлось бы ждать.\n")
        appendLine("Участок: ${Balance.HURRY_KOTO} лепесток за минуту. Сколько монет даёт лепесток, если потратить его на это и если на дождь, когда засеяны все открытые участки:\n")
        appendLine(table(listOf("Время", "Участков", "Дорастить: " + "самое дорогое из открытого", "Дождь"), marks(end).map { t -> val p = main.at(t).s; listOf(time(t), "${p.plots.count { it.open }}", (Farm.known(p).last().minute / Balance.HURRY_KOTO).f(), rainRate(p).f()) }))
        appendLine("То есть это каприз, а не способ заработать: дождь выгоднее уже с десятком участков. Зато созреет ровно то, чего не хватает прямо сейчас.\n")
        appendLine("Заказ и просьба: ${Balance.CALL_KOTO} лепесток за минуту. Та же игра, но бот зовёт следующий заказ каждый раз, как в амбаре набралось на него, а никто не просит, — раньше дождя и всего прочего. Строки — лепестков за минуту.\n")
        val calls = Balance.CALL_KOTO
        fun best(w: Way) = List(5) { play(w, 900, it) }.map { it.levels.getValue(Neighbour.TANAKA).getOrNull(4) ?: 901 }.sorted()[2].let { if (it > 900) "—" else time(it) }
        fun row(name: String, w: Way) = Games(w).let { g1 -> listOf(name, time(g1.all), "${g1.earned(120)}", "${g1.earned(240)}", "${g1.runs.map { r -> r.points.last().let { p -> p.called * 100.0 / p.petals } }.average().roundToInt()}%", best(w)) }
        appendLine(table(listOf("За минуту", "Все растения", "Монет за 2 часа", "за 4 часа", "Лепестков на это", "Танака: 5-й уровень"), listOf(row("не звать", MAIN)) + listOf(1, 2, 3, 4, 6).map { x -> callKoto(x) { row(mark(x, x == calls), HASTY) } }))
        appendLine("Ферму это не разгоняет ни при какой цене: обычно не хватает урожая, а не заказов, и лепестки нужнее на дождь. Быстрее растёт только дружба. Поэтому цена самая простая, одна на всё: лепесток за минуту.\n")

        appendLine("## 12. Происшествия\n\nПриз — столько, сколько вся ферма даёт за ${Balance.TROUBLE_MINUTES.f(0)} минуту; случаются раз в ${Balance.TROUBLE_EVERY_MS.first / 60_000}–${Balance.TROUBLE_EVERY_MS.last / 60_000} минуты на ферме.\n")
        appendLine(table(listOf("Время", "Приз, монет", "К доходу"), marks(end).drop(1).map { t -> val p = main.at(t); val q = main.at(t - 30); val inc = (p.earned - q.earned) / 30.0; val prize = maxOf(10.0, Farm.minute(p.s) * Balance.TROUBLE_MINUTES)
            listOf(time(t), "${prize.roundToInt()}", "+${(prize / ((Balance.TROUBLE_EVERY_MS.first + Balance.TROUBLE_EVERY_MS.last) / 120_000.0) * FARM_MIN / CYCLE / inc * 100).roundToInt()}%") }))
    }
    private fun marks(end: Int) = listOf(10, 30, 60, 90, 120, 180, 240, 300, 360, 480).filter { it < end } + end
    private fun person(n: Neighbour) = when (n) { Neighbour.TANAKA -> "Танака"; Neighbour.KENTA -> "Кэнта"; Neighbour.NATSU -> "Нацу" }

    @JvmStatic fun main(a: Array<String>) { val text = report(); File(a.getOrElse(0) { "docs/balance-report.md" }).writeText(text); println(text) }
}
