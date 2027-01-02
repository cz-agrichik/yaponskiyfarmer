package angr.yaponskiyfarmer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import angr.yaponskiyfarmer.core.art.FarmScene
import angr.yaponskiyfarmer.core.art.Village
import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.Act
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.Script
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Option
import angr.yaponskiyfarmer.core.school.Talk
import angr.yaponskiyfarmer.core.write.Shapes
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random

/** What is on the screen. Places lie in a stack: «back» returns to where you came from. */
sealed interface Place {
    data object Farm : Place
    data object School : Place
    data class Lesson(val id: String) : Place
    data object Grammar : Place
    data object Ideas : Place
    data object Patterns : Place
    data object Settings : Place
    /** A round of cards. */
    data object Learn : Place
    data object Words : Place
    data object Alphabet : Place
    data class SignPage(val text: String) : Place
    data object Kanji : Place
    data class GlyphPage(val text: String) : Place
    data object Library : Place
    data class Book(val id: String) : Place
    /** null — the contents. */
    data class Help(val article: String?) : Place
}

/** A word that floats up from a place on the farm: «+3». */
class Floater(val text: String, val u: Float, val v: Float, val born: Long)

/** The card that lies over the farm. */
sealed interface Sheet {
    /** What to do with this square: buy it or look at what grows. */
    data class Square(val i: Int) : Sheet
    /** The bag: which of the seeds bought to take in the hand. */
    data object Seeds : Sheet
    /** Where the seeds are bought. */
    data object Shop : Sheet
    /** What is asked for: for money, by the truck, or by [friends]. */
    data class Orders(val friends: Boolean) : Sheet
    /** One neighbour: what they want, how close they are. */
    data class Friend(val who: Neighbour) : Sheet
    /** A word with somebody. */
    data class Chat(val who: Neighbour) : Sheet
    /** A new level of friendship. */
    data class Level(val who: Neighbour, val level: Int) : Sheet
    data object Mission : Sheet
    /** One of three for the family. */
    data class Choice(val of: Treat) : Sheet
    data object Test : Sheet
}

/** The game on the screen: the save, the open place, the round of cards. The rules are in core. */
class GameModel(private val file: File, val voice: Voice) {
    private val disk = Executors.newSingleThreadExecutor()

    var save by mutableStateOf(Orders.fill(drawn(load()).let { if (it.tutorial == Tutorial.NEW) it else Farm.grow(it, System.currentTimeMillis()) })); private set
    init { disk.execute { Village.tall.size; Shapes.all.size; Words.all.size; Ways.needs(Ways.all[0]); Patterns.words.size } }   // read ahead, so that the first lesson opens at once
    private val stack = mutableStateListOf<Place>(Place.Farm)
    val place: Place get() = stack.last()
    var sheet by mutableStateOf<Sheet?>(null)
    /** When the truck left with an order; it drives around for FarmScene.TRIP seconds. */
    var left by mutableLongStateOf(0L); private set
    val floaters = mutableStateListOf<Floater>()
    /** The roof is off: one looks into the house. */
    var inside by mutableStateOf(false)
    /** From where the farm is seen; null — from the beginning (FarmScreen). */
    var camera: Camera? = null

    val canGoBack: Boolean get() = stack.size > 1 || sheet != null || hand != null
    fun back() {
        when {
            sheet != null -> sheet = null
            hand != null && stack.size == 1 -> hand = null
            stack.size > 1 -> { leave(stack.removeAt(stack.size - 1)) }
        }
    }
    private fun leave(p: Place) { if (p == Place.Learn) round = null }
    fun home() { while (stack.size > 1) leave(stack.removeAt(stack.size - 1)); sheet = null }
    private fun go(p: Place) { trouble = null; hand = null; if (place != p) stack += p }

    /** At the first time — to meet the teacher; the school with all its plans comes later. */
    fun openSchool() = if (save.met) go(Place.School) else openLesson(Lessons.hello.id)
    fun openSettings() = go(Place.Settings)
    fun openWords() = go(Place.Words)
    fun openAlphabet(a: Alphabet = Kana.current(save)) { alphabet = a; go(Place.Alphabet) }
    /** From the map of the studies to one part of it. */
    fun openStrand(k: Strand) = when (k) {
        Strand.HIRAGANA -> openAlphabet(Alphabet.HIRAGANA)
        Strand.KATAKANA -> openAlphabet(Alphabet.KATAKANA)
        Strand.WORDS -> openWords()
        Strand.GRAMMAR -> go(Place.Grammar)
        Strand.KANJI -> openKanji()
        Strand.IDEAS -> go(Place.Ideas)
        Strand.PATTERNS -> go(Place.Patterns)
    }
    fun openSign(text: String) = go(Place.SignPage(text))
    /** To the neighbour: «back» still leads to the table, not through all the signs. */
    fun turnSign(text: String) { stack.removeAt(stack.size - 1); go(Place.SignPage(text)) }
    fun openKanji() = go(Place.Kanji)
    fun openGlyph(text: String) = go(Place.GlyphPage(text))
    fun turnGlyph(text: String) { stack.removeAt(stack.size - 1); go(Place.GlyphPage(text)) }
    fun openLibrary() = go(Place.Library)
    fun openBook(id: String) = go(Place.Book(id))
    fun openHelp(article: String? = null) {
        sheet = null
        go(Place.Help(article))
        if (!save.helpSeen) put(save.copy(helpSeen = true))
    }
    /** The contents of the book from any article: the articles read on the way are closed. */
    fun helpContents() {
        while (stack.size > 1 && place is Place.Help) stack.removeAt(stack.size - 1)
        go(Place.Help(null))
    }
    fun act(a: Act) = when (a) {
        Act.TUTORIAL -> { home(); put(Tutorial.start(save, now())) }
        Act.LEARN -> study(task())
        Act.SCHOOL -> openSchool()
        Act.SETTINGS -> openSettings()
        Act.LIBRARY -> openLibrary()
        Act.KANA -> openAlphabet()
        Act.KANJI -> openKanji()
        Act.WORDS -> openWords()
    }

    // ---------------------------------------------------------------- the farm

    private fun now() = System.currentTimeMillis()

    fun ripe(i: Int): Boolean = Farm.look(save, i, now()) == Look.RIPE
    fun harvest(i: Int) {
        val s = Farm.harvest(save, i, now()) ?: return
        float("+${save.plots[i].seed!!.harvest}", i)
        put(s)
    }
    fun bare(i: Int): Boolean = Farm.look(save, i, now()) == Look.BARE
    /** The seeds taken out of the bag: while they are in the hand, a finger sows them. It isn't saved: whoever goes away puts them back. */
    var hand by mutableStateOf<Seed?>(null); private set
    /** Buying, taking and sowing are three different things: none of them does the next one. */
    fun buySeeds(x: Seed, n: Int) = Farm.buySeeds(save, x, n)?.let { put(it) }
    fun handful() = Farm.handful(save)?.let { put(it) }
    fun take(x: Seed) { if (save.seeds(x) > 0) { hand = x; sheet = null; inside = false } }
    fun putAway() { hand = null }
    /** One seed into the ground. Nothing in the hand — opens the bag. */
    fun sow(i: Int) {
        if (!bare(i)) return
        val x = hand
        if (x == null) { if (sheet == null) sheet = Sheet.Seeds; return }
        put(Farm.sow(save, i, x, now()) ?: return)
        if (save.seeds(x) == 0) hand = null
    }
    fun clear(i: Int) { sheet = null; Farm.clear(save, i)?.let { put(it) } }

    /** A tap on a square with nothing to do on it at once. */
    fun look(i: Int) { if (Farm.look(save, i, now()) in setOf(Look.CLOSED, Look.GROWING)) sheet = Sheet.Square(i) }

    fun buy(i: Int, withKoto: Boolean) {
        put((if (withKoto) Farm.landWithKoto(save, i) else Farm.landWithCoins(save, i)) ?: return)
        sheet = null
        float(Texts.newLand, i)
    }

    fun deliver(n: Int) {
        val coins = save.orders.getOrNull(n)?.coins ?: return
        put(Orders.deliver(save, n, now()) ?: return)
        drive("+$coins")
    }
    fun deliver(n: Neighbour) {
        val s = Neighbours.deliver(save, n, now()) ?: return
        sheet = null
        val (u, v) = FarmScene.PLACES.getValue(n); float(Texts.thanks, u - 1f, v - 1f)
        liked(n, s)
    }
    fun refuse(n: Neighbour) = Neighbours.refuse(save, n, now())?.let { put(it) }
    private fun drive(text: String) {
        sheet = null   // the truck is worth seeing
        if (now() - left > FarmScene.TRIP * 1000) left = now()
        float(text, Field.SIZE - 1.3f, -1.2f)
    }
    /** Keeps what has changed; a new level is worth a word. */
    private fun liked(n: Neighbour, s: Save) {
        val was = Neighbours.level(save, n); val now = Neighbours.level(s, n)
        put(s)
        if (now > was) sheet = Sheet.Level(n, now)
    }

    /** What is being told and how many of its lines are on the screen; null — one may choose what to ask. */
    var told by mutableStateOf<Pair<Chat, Int>?>(null); private set
    fun chat(t: Neighbour) { told = null; sheet = Sheet.Chat(t) }
    fun ask(c: Chat) { told = c to 1; if (c.id !in save.heard) put(save.copy(heard = save.heard + c.id)) }
    /** On from the line [from]; a line of the player brings the answer with it. After the last one — back to the questions. */
    fun hear(from: Pair<Chat, Int>) {
        if (told !== from) return
        val (c, n) = from
        told = if (n >= c.lines.size) null else c to (if (c.lines[n].mine) n + 2 else n + 1).coerceAtMost(c.lines.size)
    }
    fun refuse(n: Int) = Orders.refuse(save, n, now())?.let { put(it) }
    fun takeMission() { Missions.take(save)?.let { put(it) } }
    /** Bought; the mats are worth a look at once, the clothes are on already. */
    fun buy(x: Style) {
        put(Treats.buy(save, x) ?: return)
        sheet = null; hand = null; inside = x.of == Treat.TATAMI
        tell(Treats.page(x.of).thanks, 10_000)
    }
    fun rain() = Farm.rain(save, now())?.let { put(it) }
    /** Not to wait, for petals: a square, an order, a friend. */
    fun hurry(i: Int) { put(Farm.hurry(save, i, now()) ?: return); sheet = null }
    fun call(n: Int) = Orders.call(save, n, now())?.let { put(it) }
    fun call(n: Neighbour) = Neighbours.call(save, n, now())?.let { put(it) }

    private fun float(text: String, i: Int) = float(text, i % Field.SIZE + .5f, i / Field.SIZE + .5f)
    private fun float(text: String, u: Float, v: Float) {
        val t = now()
        floaters.removeAll { t - it.born > FLOAT_MS || (it.u == u && it.v == v) }
        floaters += Floater(text, u, v, t)
    }

    // ---------------------------------------------------------------- the troubles

    /** What is going on on the farm and has to be tapped. */
    var trouble by mutableStateOf<Trouble?>(null); private set
    /** What came of the last one; it is read for a few seconds. */
    var news by mutableStateOf<String?>(null); private set
    private var newsTill = 0L
    private fun tell(text: String, ms: Long = 6_000) { news = text; newsTill = now() + ms }
    /** So much quiet is left, ms: it goes only while the player looks at the farm. The first time they don't wait long. */
    private var quiet = 45_000L
    private var ticked = 0L
    private var last: TroubleKind? = null
    private val chance = kotlin.random.Random.Default

    fun trouble(k: TroubleKind) { if (Troubles.can(save, k)) { last = k; sheet = null; inside = false; news = null; trouble = Troubles.start(save, k, now(), chance) } }
    fun tapTrouble(i: Int) { val t = trouble ?: return; Troubles.tap(save, t, i, now(), chance)?.let { settle(it) } }
    private fun settle(t: Trouble) {
        trouble = t
        if (t.overAt == null) return
        quiet = chance.nextLong(Balance.TROUBLE_EVERY_MS.first, Balance.TROUBLE_EVERY_MS.last)
        tell(Texts.troubleOver(t))
        val s = Troubles.end(save, t)
        if (t.kind == TroubleKind.LAUNDRY) liked(Neighbour.TANAKA, s) else put(s)
    }
    private fun live() {
        val t = now(); val gap = (t - ticked).coerceIn(0, 1000); ticked = t
        if (news != null && t !in newsTill - 60_000..newsTill) news = null      // the clock may be put back
        val x = trouble
        if (x == null) {
            if (sheet == null && !inside && hand == null) quiet -= gap
            if (quiet <= 0 && sheet == null && hand == null) (TroubleKind.entries.filter { Troubles.can(save, it) }.let { l -> l.filter { it != last }.ifEmpty { l } }.randomOrNull(chance))?.let { trouble(it) }
        } else if (x.overAt != null) { if (t - x.overAt!! > Troubles.LEAVE_MS) trouble = null }
        else Troubles.step(save, x, t, chance).let { if (it !== x) settle(it) }
    }
    /** The game is put away: nobody can be caught now, so nobody comes. */
    fun sleep() { trouble = null; asleep = true }
    fun wake() { asleep = false }
    private var asleep = false

    // ---------------------------------------------------------------- the beginning and the lesson

    fun begin(lesson: Boolean) = put(if (lesson) Tutorial.start(save, now()) else Tutorial.skip(save))
    fun skipLesson() = put(Tutorial.skip(save))
    fun understood() = put(Tutorial.understood(save, now()))
    /** Something may have happened by itself: the rice got ripe. */
    fun tick() { if (Tutorial.step(save) != null) Tutorial.advance(save, now()).let { if (it != save) put(it) } else if (!asleep) live() }

    // ---------------------------------------------------------------- the school

    /** What the course offers now: the button «Учить» and everything that says «дальше». */
    fun task(): Task = Course.next(save)
    /** One subject by itself; null — there is nothing in it now. */
    fun task(k: Strand): Task? = Course.only(k, save)
    /** Does [t] — exactly what the button promised. */
    fun study(t: Task) {
        if (Tutorial.step(save) == Tutorial.Step.GOAL) understood()   // «now study» — and so they do
        val p = place
        if (p == Place.Learn || p is Place.Lesson) leave(stack.removeAt(stack.size - 1))   // from one round straight to the next: «back» doesn't go through them all
        when (t) {
            is Task.Talk -> openLesson(t.lesson.id)
            is Task.Mix -> startRound(t.subjects)
            Task.Rest -> openSchool()
        }
    }

    /** false — it was the last subject left. */
    fun setPace(k: Strand, p: Pace): Boolean { put(save.plan(k, p) ?: return false); return true }
    fun learnOnly(k: List<Strand>) = put(save.only(*k.toTypedArray()))

    // ---------------------------------------------------------------- the settings

    fun setName(x: String) = put(save.copy(name = x.replace("\n", "").trimStart().take(NAME_MAX)))
    fun setLanguage(x: Language) = put(save.copy(language = x))
    fun setCards(n: Int) = put(save.copy(cards = n))
    fun setLetters(n: Int) = put(save.copy(letters = n))
    fun setAloud(on: Boolean) { if (!on) voice.hush(); put(save.copy(aloud = on)) }
    /** From the beginning: the farm alone, or [all] — with everything learnt. */
    fun restart(all: Boolean) {
        put(drawn(if (all) save.wiped() else save.newGame()))
        left = 0; inside = false; camera = null; floaters.clear(); trouble = null; news = null; hand = null; told = null
        home()
    }

    var talk by mutableStateOf<Talk?>(null); private set
    fun openLesson(id: String) {
        val l = if (save.met) Lessons.byId.getValue(id) else Lessons.hello
        earned = 0; talk = Talk.begin(l, save.name); go(Place.Lesson(l.id))
    }
    /** On from the line [from] (a second tap on the same line does nothing). */
    fun listen(from: Talk) { if (talk === from) step(from.next()) }
    fun reply(from: Talk, o: Option) { if (talk === from) step(from.pick(o)) }
    /** The answer to «What is your name?»; empty — not said. */
    fun tell(from: Talk, name: String) { if (talk === from) { setName(name.trim()); step(from.tell(save.name)) } }
    private fun step(t: Talk) {
        if (t.over && t.lesson === Lessons.hello) { put(save.copy(met = true, koto = save.koto + Balance.KOTO_HELLO)); home(); return }
        talk = t
        if (!t.over || t.lesson.id in save.lessons) return
        earned = t.right * Balance.KOTO_LESSON
        val words = t.lesson.words.filter { it !in save.words && it !in save.wanted }
        put(save.copy(koto = save.koto + earned, lessons = save.lessons + t.lesson.id, wanted = words + save.wanted).finished(lesson = true))
    }

    // ---------------------------------------------------------------- the cards

    /** The round being played; stays after its end: the last page tells what was new. */
    var round by mutableStateOf<Round?>(null); private set
    var card by mutableStateOf<Card?>(null); private set
    var progress by mutableFloatStateOf(0f); private set
    var earned by mutableIntStateOf(0); private set
    /** The table that is open. */
    var alphabet by mutableStateOf(Alphabet.HIRAGANA)

    private fun startRound(subjects: List<Strand>) {
        val r = Round(save, subjects)
        round = r
        card = r.card
        progress = 0f; earned = 0
        go(Place.Learn)
    }

    /** Returns the petals for the answer. [slips] — lives lost while writing, [missed] — the words a sentence went wrong by. */
    fun answer(right: Boolean, slips: Int = 0, missed: List<Word> = emptyList()): Int {
        val r = round ?: return 0
        return r.answer(right, now(), slips, missed).also { keep(r, it) }
    }

    /** From the card [from] to the next one (a tap and the timer may come together — the second does nothing). */
    fun next(from: Card) {
        val r = round ?: return
        if (r.card !== from) return
        val gain = r.next(now())
        progress = r.done.toFloat() / r.size
        card = r.card
        if (from.look) keep(r, gain)
        if (r.card == null) put(save.finished(lesson = false))
    }
    /** The lesson of the farm goes on when the round is over, not in the middle of it. */
    private fun keep(r: Round, gain: Int) { earned = r.earned; put(r.into(save).let { it.copy(koto = it.koto + gain) }, lesson = false) }

    fun toggleDeck(id: String) = put(save.copy(off = if (id in save.off) save.off - id else save.off + id))

    // ---------------------------------------------------------------- the reader

    val script: Script get() = Script.entries.firstOrNull { it.name == save.script } ?: Script.KIRIJI
    fun setScript(s: Script) = put(save.copy(script = s.name))
    fun remember(w: Word) { if (w.id !in save.words && w.id !in save.wanted) put(save.copy(wanted = save.wanted + w.id)) }
    fun forget(w: Word) = put(save.copy(wanted = save.wanted - w.id))
    /** All the questions of a story are answered; returns the kotodama (only for the first time). */
    fun finishStory(id: String, right: Int): Int {
        if (id in save.read) return 0
        val gain = right * Balance.KOTO_STORY
        put(save.copy(koto = save.koto + gain, read = save.read + id))
        return gain
    }

    // ---------------------------------------------------------------- the test panel (debug builds only)

    fun testGift() = put(save.copy(koto = save.koto + 250, coins = save.coins + 500, stock = Crop.entries.associateWith { save.has(it) + 50 }))
    fun testRipen() = put(save.copy(plots = save.plots.map { if (it.sownAt == null) it else it.copy(sownAt = 0) }))
    fun testLearnt() {
        fun up(m: Map<String, WordState>) = m.mapValues { WordState(Balance.LEARNT, now()) }
        put(save.copy(words = up(save.words), signs = up(save.signs), kanji = up(save.kanji), patterns = up(save.patterns)))
    }
    /** The farm for the screenshots: nothing of it is written, the player's own one comes back with the next start. */
    var showcase by mutableStateOf(false); private set
    fun testShowcase() { flush(); showcase = true; save = Showcase.save(now()); camera = null; sheet = null }
    fun testLessons() = put(save.copy(lessons = if (save.lessons.size == Lessons.all.size) emptySet() else Lessons.byId.keys))

    // ---------------------------------------------------------------- the file

    /** The player's own number: by it everybody goes their own way (Ways). */
    private fun drawn(s: Save) = if (s.seed != 0) s else s.copy(seed = Random.nextInt(1, Int.MAX_VALUE))

    private fun put(s: Save, lesson: Boolean = true) {
        // the first rice begins to grow when the game itself begins, not at the pictures before it
        val g = if (s.tutorial == Tutorial.NEW) s else Farm.grow(s, now())
        val x = Orders.fill(if (lesson) Tutorial.advance(g, now()) else g)
        save = x
        if (!showcase) disk.execute { write(x) }
    }

    fun flush() { if (showcase) return; val s = save; disk.execute { write(s) } }

    private fun write(s: Save) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(s.toJson())
            if (!tmp.renameTo(file)) { file.writeText(s.toJson()); tmp.delete() }
        }
    }

    private fun load(): Save {
        if (!file.exists()) return Save()
        val text = runCatching { file.readText() }.getOrDefault("")
        Save.fromJson(text)?.let { return it }
        runCatching { file.copyTo(File(file.path + ".bad"), overwrite = true) }   // can't be read — kept aside, not lost
        return Save()
    }

    companion object { const val FLOAT_MS = 1600L; const val NAME_MAX = 16 }
}
