package angr.yaponskiyfarmer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.help.Act
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.Script
import angr.yaponskiyfarmer.core.write.Shapes
import java.io.File
import java.util.concurrent.Executors

/** What is on the screen. Places lie in a stack: «back» returns to where you came from. */
sealed interface Place {
    data object Farm : Place
    data object Learn : Place
    data object Words : Place
    data object Alphabet : Place
    data object KanaRound : Place
    data class SignPage(val text: String) : Place
    data object Books : Place
    data class Book(val id: String) : Place
    /** null — the contents. */
    data class Help(val article: String?) : Place
}

/** A word that floats up from a square: «+3». */
class Floater(val text: String, val square: Int, val born: Long)

/** What a finger does to the squares it goes over. */
enum class Verb { SOW, HARVEST }

/** The game on the screen: the save, the open place, the round of cards. The rules are in core. */
class GameModel(private val file: File, val voice: Voice) {
    private val disk = Executors.newSingleThreadExecutor()

    var save by mutableStateOf(load()); private set
    init { disk.execute { Shapes.all.size; Words.all.size } }   // read ahead, so that the first lesson opens at once
    private val stack = mutableStateListOf<Place>(Place.Farm)
    val place: Place get() = stack.last()
    /** The closed square being bought. */
    var buying by mutableStateOf<Int?>(null)
    var testPanel by mutableStateOf(false)
    val floaters = mutableStateListOf<Floater>()

    val canGoBack: Boolean get() = stack.size > 1 || buying != null || testPanel
    fun back() {
        when {
            buying != null -> buying = null
            testPanel -> testPanel = false
            stack.size > 1 -> { when (stack.removeAt(stack.size - 1)) { Place.Learn -> round = null; Place.KanaRound -> kana = null; else -> {} } }
        }
    }
    fun home() { while (stack.size > 1) stack.removeAt(stack.size - 1); round = null; kana = null; buying = null }
    private fun go(p: Place) { if (place != p) stack += p }

    fun openWords() = go(Place.Words)
    fun openAlphabet() { alphabet = Kana.current(save); go(Place.Alphabet) }
    fun openSign(text: String) = go(Place.SignPage(text))
    /** To the neighbour: «back» still leads to the table, not through all the signs. */
    fun turnSign(text: String) { stack.removeAt(stack.size - 1); go(Place.SignPage(text)) }
    fun openBooks() = go(Place.Books)
    fun openBook(id: String) = go(Place.Book(id))
    fun openHelp(article: String? = null) {
        buying = null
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
        Act.BOOKS -> openBooks()
        Act.KANA -> openAlphabet()
        Act.WORDS -> openWords()
    }

    // ---------------------------------------------------------------- the farm

    private fun now() = System.currentTimeMillis()

    fun verbAt(i: Int): Verb? = when (Farm.look(save, i, now())) { Look.EMPTY -> Verb.SOW; Look.RIPE -> Verb.HARVEST; else -> null }

    fun work(i: Int, verb: Verb) {
        val s = (if (verb == Verb.SOW) Farm.sow(save, i, now()) else Farm.harvest(save, i, now())) ?: return
        put(s)
        if (verb == Verb.HARVEST) float("+${Balance.HARVEST}", i)
    }

    /** A tap on a square with nothing to do on it. */
    fun look(i: Int) {
        when (Farm.look(save, i, now())) {
            Look.CLOSED -> buying = i
            Look.GROWING -> float(Texts.ripeIn(Farm.msLeft(save.plots[i], now())), i)
            else -> {}
        }
    }

    fun buy(i: Int, withKoto: Boolean) {
        put((if (withKoto) Farm.openWithKoto(save, i) else Farm.openWithCoins(save, i)) ?: return)
        buying = null
        float(Texts.newPlot, i)
    }

    fun sell() = Farm.sell(save)?.let { put(it) }
    fun rain() = Farm.rain(save, now())?.let { put(it) }

    private fun float(text: String, i: Int) {
        val t = now()
        floaters.removeAll { t - it.born > FLOAT_MS || it.square == i }
        floaters += Floater(text, i, t)
    }

    // ---------------------------------------------------------------- the beginning and the lesson

    fun begin(lesson: Boolean) = put(if (lesson) Tutorial.start(save, now()) else Tutorial.skip(save))
    fun skipLesson() = put(Tutorial.skip(save))
    fun understood() = put(Tutorial.understood(save, now()))
    /** Something may have happened by itself: the rice got ripe. */
    fun tick() { if (Tutorial.step(save) != null) Tutorial.advance(save, now()).let { if (it != save) put(it) } }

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
    }

    // ---------------------------------------------------------------- the alphabet

    var alphabet by mutableStateOf(Alphabet.HIRAGANA)
    private var kana: KanaRound? = null
    var signCard by mutableStateOf<SignCard?>(null); private set
    var newSigns by mutableStateOf<List<Sign>>(emptyList()); private set

    fun startKana(a: Alphabet) {
        val r = KanaRound(a, save, now())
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

    fun testGift() = put(save.copy(koto = save.koto + 50, coins = save.coins + 500))
    fun testRipen() = put(save.copy(plots = save.plots.map { if (it.sownAt == null) it else it.copy(sownAt = 0) }))
    fun testDue() = put(save.copy(words = save.words.mapValues { it.value.copy(due = 0) }, signs = save.signs.mapValues { it.value.copy(due = 0) }))
    fun testReset() { put(Save()); testPanel = false }

    // ---------------------------------------------------------------- the file

    private fun put(s: Save, lesson: Boolean = true) {
        val x = if (lesson) Tutorial.advance(s, now()) else s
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

    companion object { const val FLOAT_MS = 1600L }
}
