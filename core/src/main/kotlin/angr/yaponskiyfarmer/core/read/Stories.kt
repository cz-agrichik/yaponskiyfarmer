package angr.yaponskiyfarmer.core.read

import angr.yaponskiyfarmer.core.learn.Word
import angr.yaponskiyfarmer.core.learn.Words

/** The form a word has in the text and the grammar article about it. */
enum class Form(val code: String, val label: String, val article: String) {
    MASU("masu", "вежливая форма: делает или сделает", "g:masu"),
    MASEN("masen", "вежливое «не»: не делает", "g:masu"),
    MASHITA("mashita", "вежливое прошедшее: сделал", "g:masu"),
    MASENDESHITA("masendeshita", "вежливое прошедшее с «не»: не сделал", "g:masu"),
    TE("te", "форма て: «сделал — и…»", "g:te"),
    TEIMASU("teimasu", "действие идёт сейчас или длится", "g:teiru"),
    TEIMASEN("teimasen", "сейчас этого не происходит", "g:teiru"),
    TEKUDASAI("tekudasai", "форма て для просьбы", "g:tekudasai"),
    STEM("stem", "основа: «чтобы сделать» перед に", "g:niiku"),
    KUTE("kute", "форма くて: «какой — и…»", "g:iadj"),
    KUNAI("kunai", "«не» у прилагательного", "g:iadj"),
    KATTA("katta", "прошедшее время прилагательного", "g:iadj"),
    HOUR("hour", "число со счётным словом", "g:counters"),
    NAN("nan", "何 перед «д», «т», «н» читается «нан»", "g:questions"),
    POLITE("polite", "вежливая приставка お", "g:polite");
    companion object { fun of(code: String) = entries.firstOrNull { it.code == code } ?: error("Нет формы «$code»") }
}

/** Particles and です: the same few in every sentence, explained once. */
class Particle(val gloss: String, val article: String)
object Particles {
    val all: Map<String, Particle> = mapOf(
        "は" to Particle("тема: о чём речь", "g:wa"), "が" to Particle("кто или что именно", "g:ga"), "を" to Particle("на что направлено действие", "g:o"),
        "に" to Particle("где, куда, когда, кому", "g:ni"), "へ" to Particle("в сторону, куда", "g:e"), "で" to Particle("где делают; чем", "g:de"),
        "と" to Particle("«и», «с»; перед «говорить» — конец чужих слов", "g:to"), "も" to Particle("тоже, и; «ни… ни…»", "g:mo"), "の" to Particle("чей, какой", "g:no"),
        "か" to Particle("вопрос", "g:ka"), "よ" to Particle("«имей в виду!»", "g:yo-ne"), "ね" to Particle("«правда?»", "g:yo-ne"),
        "から" to Particle("от, с; потому что", "g:kara-made"), "まで" to Particle("до", "g:kara-made"), "だけ" to Particle("только", "g:dake"),
        "です" to Particle("есть, является", "g:desu"), "でした" to Particle("был, была", "g:desu"),
    )
}

/** A word of a story. [gloss] — what it means right here; [word] — its card in the decks (null — a name, a particle, a dot). */
class Token(val ja: JaWord, val gloss: String?, val word: Word?, val form: Form?, val particle: Particle?)
class Sentence(val tokens: List<Token>, val ru: String) { val say: String get() = tokens.joinToString("") { it.ja.text } }
class Question(val ask: String, val answers: List<String>) { val right: String get() = answers[0] }
class Story(val id: String, val title: List<JaWord>, val titleRu: String, val about: String, val paragraphs: List<List<Sentence>>, val questions: List<Question>) {
    val sentences: List<Sentence> get() = paragraphs.flatten()
    val words: Set<Word> by lazy { sentences.flatMap { s -> s.tokens.mapNotNull { it.word } }.toSet() }
    /** How many of the story's different words are met already, 0…1. */
    fun known(ids: Set<String>): Float = words.count { it.id in ids } / words.size.toFloat()
}

object Stories {
    val all: List<Story> by lazy { parse(Stories::class.java.getResourceAsStream("/stories/all.txt")!!.use { it.readBytes().toString(Charsets.UTF_8) }) }
    fun of(id: String) = all.first { it.id == id }
    /** What the librarian offers: the first one not read yet, they go from the easy to the hard; null — all are read. */
    fun next(read: Set<String>): Story? = all.firstOrNull { it.id !in read }

    fun parse(text: String): List<Story> {
        val out = ArrayList<Story>()
        var head: List<String>? = null
        var paragraphs = ArrayList<ArrayList<Sentence>>()
        var questions = ArrayList<Question>()
        var tokens: List<Token>? = null
        fun close() { head?.let { h -> out += Story(h[0], Ja.phrase(h[1]), h[2], h[3], paragraphs.filter { it.isNotEmpty() }, questions) }; paragraphs = arrayListOf(ArrayList()); questions = ArrayList() }
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("//") -> {}
                line.startsWith("## ") -> { close(); head = line.drop(3).split(';', limit = 4).map { it.trim() } }
                line.isEmpty() -> if (head != null) paragraphs += ArrayList<Sentence>()
                line.startsWith("> ") -> { paragraphs.last() += Sentence(tokens ?: error("Перевод без предложения: $line"), line.drop(2)); tokens = null }
                line.startsWith("? ") -> { val f = line.drop(2).split('|').map { it.trim() }; questions += Question(f[0], f.drop(1)) }
                else -> { require(tokens == null) { "Предложение без перевода перед: $line" }; tokens = sentence(line) }
            }
        }
        close()
        return out
    }

    // the translations may have spaces inside: a new word begins where the Russian letters end
    private val gap = Regex("\\s+(?=[^\\u0400-\\u04FF\\s])")
    private val shape = Regex("([^={]+)(?:=([^{]*))?(?:\\{([^}]*)\\})?")

    private fun sentence(line: String): List<Token> = line.split(gap).map { piece ->
        val (jp, gloss, lemma) = (shape.matchEntire(piece) ?: error("Не разобрать «$piece»")).destructured
        val ja = Ja.word(jp)
        val particle = Particles.all[ja.text]
        when {
            ja.isMark -> Token(ja, null, null, null, null)
            lemma == "-" || particle != null -> Token(ja, gloss.ifEmpty { null }, null, null, particle)
            lemma.isNotEmpty() -> {
                val (key, form) = lemma.split(';')
                Token(ja, gloss, find(key) ?: error("Нет слова «$key» в колодах: $line"), Form.of(form), null)
            }
            else -> Token(ja, gloss, find("${ja.text}:${ja.kana}") ?: find(ja.kana) ?: error("Нет слова «${ja.text}» в колодах: $line"), null, null)
        }
    }

    /** «行く», «元気:げんき» or just kana. */
    private fun find(key: String): Word? {
        val f = key.split(':')
        return if (f.size == 2) Words.all.firstOrNull { it.kanji == f[0] && it.kana == f[1] } else Words.all.firstOrNull { it.kanji == key } ?: Words.all.firstOrNull { it.kana == key }
    }
}
