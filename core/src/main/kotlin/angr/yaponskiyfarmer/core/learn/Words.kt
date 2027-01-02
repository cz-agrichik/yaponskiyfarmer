package angr.yaponskiyfarmer.core.learn

/** A word of a deck. [id] is the key of the player's progress — never change it. [theme] — where the wrong answers come from. */
class Word(val id: String, val kanji: String, private val marked: String, val ru: String, val theme: String, say: String) {
    val kana: String = Kiriji.plain(marked)
    val syllables: List<String> = Kiriji.syllables(marked)
    val kiriji: String = syllables.joinToString("")
    /** What the phone's Japanese voice reads: kanji give the right pitch, kana — the right reading. */
    val say: String = say.ifEmpty { kanji }
    /** The letters it is written with; a small one goes with the one before it: しゃ, フィ. */
    val letters: List<String> = buildList { for (c in kana) if (c in "ゃゅょャュョァィゥェォ" && isNotEmpty()) add(removeAt(lastIndex) + c) else add("$c") }
    /** Can be put together from letters: not too short, not too long. In こんにちは the は isn't read as it is written, so that one can't. */
    val buildable: Boolean get() = letters.size in 2..5 && '*' !in marked
    /** One of the first forty: the village and the house, what the farm is about. */
    val first: Boolean get() = ':' !in id
    override fun toString() = "$kiriji — $ru"
}

class Deck(val id: String, val title: String, val words: List<Word>, /** counts towards the exam */ val exam: Boolean = true)

/** All the words: the first forty, the N5 list by themes, the words of the stories that are not on the list. */
object Words {
    val decks: List<Deck> by lazy {
        listOf(Deck("start", "Первые слова", parseFirst(text("a1")))) + parseThemes(text("n5")) + Deck("stories", "Слова из рассказов", parseThemes(text("stories")).flatMap { it.words }, exam = false)
    }
    val all: List<Word> by lazy { decks.flatMap { it.words } }
    /** The exam's list. */
    val n5: List<Word> by lazy { decks.filter { it.exam }.flatMap { it.words } }
    val byId: Map<String, Word> by lazy { all.associateBy { it.id } }
    fun deckOf(w: Word): Deck = decks.first { w in it.words }
    private val deck: Map<String, Deck> by lazy { decks.flatMap { d -> d.words.map { it.id to d } }.toMap() }
    internal fun deckOf(id: String): Deck = deck.getValue(id)

    /** As the data files call a word: «行く», «元気:げんき» or just kana. */
    fun look(key: String): Word? {
        val f = key.split(':')
        return if (f.size == 2) all.firstOrNull { it.kanji == f[0] && it.kana == f[1] } else all.firstOrNull { it.kanji == key } ?: all.firstOrNull { it.kana == key }
    }
    fun find(key: String, kana: String? = null): Word = look(key) ?: kana?.let(::look) ?: error("Нет слова «$key» в колодах")

    private fun text(name: String) = Words::class.java.getResourceAsStream("/words/$name.csv")!!.use { it.readBytes().toString(Charsets.UTF_8) }
    private fun lines(csv: String) = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && (!it.startsWith("#") || it.startsWith("## ")) }

    /** a1.csv: id;kanji;kana;meaning;theme;what to say. */
    fun parseFirst(csv: String): List<Word> = lines(csv).map { line ->
        val f = line.split(';').map { it.trim() }
        require(f.size >= 5) { "В строке слова меньше пяти полей: $line" }
        Word(f[0], f[1], f[2], f[3], f[4], f.getOrElse(5) { "" })
    }.toList()

    /** n5.csv: «## deck;title», then kanji;kana;meaning[;=]. The meaning may have a «;» inside. */
    fun parseThemes(csv: String): List<Deck> {
        val out = ArrayList<Pair<List<String>, ArrayList<Word>>>()
        for (line in lines(csv)) {
            if (line.startsWith("## ")) { out += line.drop(3).split(';') to ArrayList(); continue }
            val byKana = line.endsWith(";=")
            val f = line.removeSuffix(";=").split(';', limit = 3).map { it.trim() }
            require(f.size == 3 && out.isNotEmpty()) { "Не разобрать строку: $line" }
            val kana = Kiriji.plain(f[1])
            out.last().second += Word("${f[0]}:$kana", f[0], f[1], f[2], out.last().first[0], if (byKana) kana else "")
        }
        return out.map { (head, words) -> Deck(head[0], head[1], words) }
    }
}
