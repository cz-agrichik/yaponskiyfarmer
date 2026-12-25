package angr.yaponskiyfarmer.core.read

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.learn.Word
import angr.yaponskiyfarmer.core.learn.Words

/** The form a word has in the text and the grammar article about it: grammar/forms.txt. */
class Form(val code: String, val label: String, val article: String) {
    companion object {
        val all: List<Form> by lazy { Data.lines("grammar/forms.txt").map { l -> val (code, label, article) = l.split(';'); Form(code, label, article) } }
        fun of(code: String) = all.firstOrNull { it.code == code } ?: error("Нет формы «$code»")
    }
}

/** Particles and です: the same few in every sentence, explained once (grammar/particles.txt). [closes] — a piece of the sentence that can change places ends with it. */
class Particle(val gloss: String, val article: String, val closes: Boolean)
object Particles {
    val all: Map<String, Particle> by lazy { Data.lines("grammar/particles.txt").associate { l -> val f = l.split(" | "); f[0] to Particle(f[1], f[2], f.getOrNull(3) == "+") } }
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
    val all: List<Story> by lazy { parse(Data.text("stories/all.txt")) }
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
