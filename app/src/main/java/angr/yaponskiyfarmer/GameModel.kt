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
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.Script
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Option
import angr.yaponskiyfarmer.core.school.Talk
import angr.yaponskiyfarmer.core.write.Shapes
import java.io.File
import java.util.concurrent.Executors

/** What is on the screen. Places lie in a stack: «back» returns to where you came from. */
sealed interface Place {
    data object Farm : Place
    data object School : Place
    data class Lesson(val id: String) : Place
    data object Grammar : Place
    data object Ideas : Place
    data object Settings : Place
    data object Learn : Place
    data object Words : Place
    data object Alphabet : Place
    data object KanaRound : Place
    data class SignPage(val text: String) : Place
    data object Kanji : Place
    data object KanjiRound : Place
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
    /** What to do with this square: buy it, build on it, look at what grows. */
    data class Square(val i: Int) : Sheet
    data object Orders : Sheet
    data object Mission : Sheet
    data object Test : Sheet
}

/** What a finger does to the squares it goes over. */
enum class Verb { SOW, HARVEST }

/** The game on the screen: the save, the open place, the round of cards. The rules are in core. */
class GameModel(private val file: File, val voice: Voice) {
    private val disk = Executors.newSingleThreadExecutor()

    var save by mutableStateOf(Orders.fill(load())); private set
    init { disk.execute { Village.tall.size; Shapes.all.size; Words.all.size; Lessons.all.size } }   // read ahead, so that the first lesson opens at once
    private val stack = mutableStateListOf<Place>(Place.Farm)
    val place: Place get() = stack.last()
    var sheet by mutableStateOf<Sheet?>(null)
    /** When the truck left with an order; it drives around for FarmScene.TRIP seconds. */
    var left by mutableLongStateOf(0L); private set
    val floaters = mutableStateListOf<Floater>()
    /** The roof is off: one looks into the house. */
    var inside by mutableStateOf(false)

    val canGoBack: Boolean get() = stack.size > 1 || sheet != null
    fun back() {
        when {
            sheet != null -> sheet = null
            stack.size > 1 -> { leave(stack.removeAt(stack.size - 1)) }
        }
    }
    private fun leave(p: Place) { when (p) { Place.Learn -> round = null; Place.KanaRound -> kana = null; Place.KanjiRound -> glyphs = null; else -> {} } }
    fun home() { while (stack.size > 1) leave(stack.removeAt(stack.size - 1)); sheet = null }
    private fun go(p: Place) { if (place != p) stack += p }

    fun openSchool() = go(Place.School)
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
        Act.LEARN -> startRound()
        Act.SCHOOL -> openSchool()
        Act.SETTINGS -> openSettings()
        Act.LIBRARY -> openLibrary()
        Act.KANA -> openAlphabet()
        Act.KANJI -> openKanji()
        Act.WORDS -> openWords()
    }

    // ---------------------------------------------------------------- the farm

    private fun now() = System.currentTimeMillis()

    fun verbAt(i: Int): Verb? = when (Farm.look(save, i, now())) { Look.EMPTY -> Verb.SOW; Look.RIPE -> Verb.HARVEST; else -> null }

    fun work(i: Int, verb: Verb) {
        val s = (if (verb == Verb.SOW) Farm.sow(save, i, now()) else Farm.harvest(save, i, now())) ?: return
        if (verb == Verb.HARVEST) float("+${save.plots[i].bed!!.harvest}", i)
        put(s)
    }

    /** A tap on a square with nothing to do on it at once. */
    fun look(i: Int) { if (Farm.look(save, i, now()) in setOf(Look.CLOSED, Look.BARE, Look.GROWING)) sheet = Sheet.Square(i) }

    fun buy(i: Int, withKoto: Boolean) {
        put((if (withKoto) Farm.landWithKoto(save, i) else Farm.landWithCoins(save, i)) ?: return)
        sheet = null
        float(Texts.newLand, i)
    }
    fun build(i: Int, c: Crop) { Farm.build(save, i, c)?.let { put(it); sheet = null; float(c.ru.bed, i) } }
    fun sellBed(i: Int) { val c = save.plots[i].bed ?: return; Farm.sellBed(save, i)?.let { put(it); sheet = null; float("+${Balance.bedBack(c)}", i) } }

    fun deliver(n: Int) {
        val coins = save.orders.getOrNull(n)?.coins ?: return
        put(Orders.deliver(save, n, now()) ?: return)
        sheet = null   // the truck is worth seeing
        if (now() - left > FarmScene.TRIP * 1000) left = now()
        float("+$coins", Field.SIZE - 1.3f, -1.2f)
    }
    fun refuse(n: Int) = Orders.refuse(save, n, now())?.let { put(it) }
    fun takeMission() { Missions.take(save)?.let { put(it) } }
    fun rain() = Farm.rain(save, now())?.let { put(it) }

    private fun float(text: String, i: Int) = float(text, i % Field.SIZE + .5f, i / Field.SIZE + .5f)
    private fun float(text: String, u: Float, v: Float) {
        val t = now()
        floaters.removeAll { t - it.born > FLOAT_MS || (it.u == u && it.v == v) }
        floaters += Floater(text, u, v, t)
    }

    // ---------------------------------------------------------------- the beginning and the lesson

    fun begin(lesson: Boolean) = put(if (lesson) Tutorial.start(save, now()) else Tutorial.skip(save))
    fun skipLesson() = put(Tutorial.skip(save))
    fun understood() = put(Tutorial.understood(save, now()))
    /** Something may have happened by itself: the rice got ripe. */
    fun tick() { if (Tutorial.step(save) != null) Tutorial.advance(save, now()).let { if (it != save) put(it) } }

    // ---------------------------------------------------------------- the school

    /** What the course offers now: the button «Учить» and everything that says «дальше». */
    fun task(): Task = Course.next(save, now())
    /** One subject by itself; null — there is nothing in it now. */
    fun task(k: Strand): Task? = Course.only(k, save, now())
    /** Does [t] — exactly what the button promised. */
    fun study(t: Task) {
        val p = place
        if (p == Place.Learn || p == Place.KanaRound || p == Place.KanjiRound || p is Place.Lesson) leave(stack.removeAt(stack.size - 1))   // from one round straight to the next: «back» doesn't go through them all
        when (t) {
            is Task.Talk -> openLesson(t.lesson.id)
            is Task.Signs -> startKana(t.alphabet, t.row.isNotEmpty())
            is Task.Words -> startRound()
            is Task.Kanji -> startKanji(t.row.isNotEmpty())
            is Task.Early -> t.strand.alphabet?.let { startKana(it) } ?: if (t.strand == Strand.KANJI) startKanji() else startRound()
            Task.Rest -> openSchool()
        }
    }

    /** false — it was the last subject left. */
    fun setPace(k: Strand, p: Pace): Boolean { put(save.plan(k, p) ?: return false); return true }
    fun learnOnly(k: List<Strand>) = put(save.only(*k.toTypedArray()))

    // ---------------------------------------------------------------- the settings

    fun setName(x: String) = put(save.copy(name = x.replace("\n", "").trimStart().take(NAME_MAX)))
    fun setLanguage(x: Language) = put(save.copy(language = x))
    /** From the beginning: the farm alone, or [all] — with everything learnt. */
    fun restart(all: Boolean) {
        put(if (all) save.wiped() else save.newGame())
        left = 0; inside = false; floaters.clear()
        home()
    }

    var talk by mutableStateOf<Talk?>(null); private set
    fun openLesson(id: String) { earned = 0; talk = Talk.begin(Lessons.byId.getValue(id)); go(Place.Lesson(id)) }
    /** On from the line [from] (a second tap on the same line does nothing). */
    fun listen(from: Talk) { if (talk === from) step(from.next()) }
    fun reply(from: Talk, o: Option) { if (talk === from) step(from.pick(o)) }
    private fun step(t: Talk) {
        talk = t
        if (!t.over || t.lesson.id in save.lessons) return
        earned = t.right * Balance.KOTO_LESSON
        val words = t.lesson.words.filter { it !in save.words && it !in save.wanted }
        put(save.copy(koto = save.koto + earned, lessons = save.lessons + t.lesson.id, wanted = words + save.wanted).finished(t.lesson.strand))
    }

    // ---------------------------------------------------------------- the cards

    private var round: Round? = null
    var card by mutableStateOf<Card?>(null); private set
    var progress by mutableFloatStateOf(0f); private set
    var earned by mutableIntStateOf(0); private set
    var newWords by mutableStateOf<List<Word>>(emptyList()); private set

    fun startRound() {
        val r = Study.round(save, now())
        round = r
        card = r.card
        progress = 0f; earned = 0; newWords = emptyList()
        go(Place.Learn)
    }

    /** Returns the kotodama for the answer. */
    fun answer(right: Boolean): Int {
        val r = round ?: return 0
        val gain = r.answer(right, now())
        earned = r.earned
        // the lesson goes on when the round is over, not in the middle of it
        put(save.copy(koto = save.koto + gain, words = r.progress, wanted = save.wanted.filter { it !in r.progress }), lesson = false)
        return gain
    }

    /** From the card [from] to the next one (a tap and the timer may come together — the second does nothing). */
    fun next(from: Card) {
        val r = round ?: return
        if (r.card !== from) return
        r.next()
        progress = r.done.toFloat() / (r.done + r.left)
        newWords = r.newWords.toList()
        card = r.card
        if (r.card == null) put(save.finished(Strand.WORDS))
    }

    // ---------------------------------------------------------------- the alphabet

    var alphabet by mutableStateOf(Alphabet.HIRAGANA)
    private var kana: KanaRound? = null
    var signCard by mutableStateOf<SignCard?>(null); private set
    var newSigns by mutableStateOf<List<Sign>>(emptyList()); private set

    fun startKana(a: Alphabet, fresh: Boolean = true) {
        val r = KanaRound(a, save, now(), fresh = fresh)
        kana = r
        alphabet = a
        signCard = r.card
        progress = 0f; earned = 0; newSigns = emptyList()
        go(Place.KanaRound)
    }

    fun answerSign(right: Boolean) {
        val r = kana ?: return
        val gain = r.answer(right, now())
        earned = r.earned
        put(save.copy(koto = save.koto + gain, signs = r.progress), lesson = false)
    }

    fun nextSign(from: SignCard) {
        val r = kana ?: return
        if (r.card !== from) return
        r.next()
        progress = r.done.toFloat() / (r.done + r.left)
        newSigns = r.newSigns.toList()
        signCard = r.card
        if (r.card == null) put(save.finished(alphabet.strand))
    }

    // ---------------------------------------------------------------- the kanji

    private var glyphs: GlyphRound? = null
    var glyphCard by mutableStateOf<GlyphCard?>(null); private set
    var newGlyphs by mutableStateOf<List<Glyph>>(emptyList()); private set

    fun startKanji(fresh: Boolean = true) {
        val r = GlyphRound(save, now(), fresh = fresh)
        glyphs = r
        glyphCard = r.card
        progress = 0f; earned = 0; newGlyphs = emptyList()
        go(Place.KanjiRound)
    }

    fun answerGlyph(right: Boolean) {
        val r = glyphs ?: return
        val gain = r.answer(right, now())
        earned = r.earned
        put(save.copy(koto = save.koto + gain, kanji = r.progress), lesson = false)
    }

    fun nextGlyph(from: GlyphCard) {
        val r = glyphs ?: return
        if (r.card !== from) return
        r.next()
        progress = r.done.toFloat() / (r.done + r.left)
        newGlyphs = r.newGlyphs.toList()
        glyphCard = r.card
        if (r.card == null) put(save.finished(Strand.KANJI))
    }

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

    fun testGift() = put(save.copy(koto = save.koto + 50, coins = save.coins + 500, stock = Crop.entries.associateWith { save.has(it) + 50 }))
    fun testRipen() = put(save.copy(plots = save.plots.map { if (it.sownAt == null) it else it.copy(sownAt = 0) }))
    fun testDue() = put(save.copy(words = save.words.mapValues { it.value.copy(due = 0) }, signs = save.signs.mapValues { it.value.copy(due = 0) }, kanji = save.kanji.mapValues { it.value.copy(due = 0) }))
    fun testLessons() = put(save.copy(lessons = if (save.lessons.size == Lessons.all.size) emptySet() else Lessons.byId.keys))

    // ---------------------------------------------------------------- the file

    private fun put(s: Save, lesson: Boolean = true) {
        val x = Orders.fill(if (lesson) Tutorial.advance(s, now()) else s)
        save = x
        disk.execute { write(x) }
    }

    fun flush() { val s = save; disk.execute { write(s) } }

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

    companion object { const val FLOAT_MS = 1600L; private const val NAME_MAX = 16 }
}
