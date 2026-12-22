package angr.yaponskiyfarmer.core.help

import angr.yaponskiyfarmer.core.learn.Kiriji
import angr.yaponskiyfarmer.core.learn.Word
import angr.yaponskiyfarmer.core.learn.Words
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.JaWord

class Example(val ja: List<JaWord>, val ru: String)
/** [covers] — which of the 84 points of the common N5 list it closes. */
class GrammarPoint(val id: String, val group: String, val form: String, val brief: String, val text: List<String>, val examples: List<Example>, val covers: List<Int>)
class Kanji(val sign: Char, val group: String, val on: List<String>, val kun: List<String>, val ru: String, /** is on Waller's shorter list, too */ val core: Boolean) {
    /** The words of the exam's decks written with it. */
    val words: List<Word> by lazy { Words.n5.filter { sign in it.kanji } }
    /** A reading in kiriji, without the dot that shows where the changing end begins. */
    fun kiriji(reading: String) = Kiriji.of(reading.replace(".", ""))
}

object N5 {
    val grammar: List<GrammarPoint> by lazy { parseGrammar(text("/grammar/n5.txt")) }
    val kanji: List<Kanji> by lazy { parseKanji(text("/words/kanji.csv")) }

    private fun text(path: String) = N5::class.java.getResourceAsStream(path)!!.use { it.readBytes().toString(Charsets.UTF_8) }

    fun parseGrammar(src: String): List<GrammarPoint> {
        val out = ArrayList<GrammarPoint>()
        var group = ""
        for (block in src.split(Regex("\\n(?=#)"))) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }
            if (lines.isEmpty()) continue
            if (lines[0].startsWith("## ")) { group = lines[0].drop(3); continue }
            val h = lines[0].drop(2).split(';', limit = 3).map { it.trim() }
            val body = lines.drop(1)
            out += GrammarPoint(h[0], group, h[1], h[2],
                body.filter { !it.startsWith("> ") && !it.startsWith("= ") },
                body.filter { it.startsWith("> ") }.map { l -> val (jp, ru) = l.drop(2).split(" :: "); Example(Ja.phrase(jp), ru) },
                body.first { it.startsWith("= ") }.drop(2).split(' ').mapNotNull { it.toIntOrNull() })
        }
        return out
    }

    fun parseKanji(src: String): List<Kanji> {
        var group = ""
        return src.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { l ->
            if (l.startsWith("## ")) { group = l.drop(3); return@mapNotNull null }
            if (l.startsWith("#")) return@mapNotNull null
            val f = l.split(';', limit = 4)
            Kanji(f[0][0], group, f[1].split(',').filter { it.isNotEmpty() }, f[2].split(',').filter { it.isNotEmpty() }, f[3], f[0].endsWith("*"))
        }
    }
}
