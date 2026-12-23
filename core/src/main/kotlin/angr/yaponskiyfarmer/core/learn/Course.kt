package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons
import kotlin.random.Random

/** How much of a subject the player wants. */
enum class Pace(val weight: Float) { OFF(0f), NORMAL(1f), MORE(2.5f) }

/** What to study now. */
sealed interface Task {
    class Talk(val lesson: Lesson) : Task
    /** A round of the alphabet: [row] — the new signs, [due] — how many to repeat. */
    class Signs(val alphabet: Alphabet, val row: List<Sign>, val due: Int) : Task
    /** A round of words: [fresh] — there will be new ones. */
    class Words(val fresh: Boolean, val due: Int) : Task
    /** A round of kanji: [row] — the new ones, [due] — how many to repeat. */
    class Kanji(val row: List<Glyph>, val due: Int) : Task
    /** Nothing is due and nothing new fits in the head: a round of what is known, ahead of time. */
    class Early(val strand: Strand) : Task
    /** All that was chosen is learnt. */
    data object Rest : Task
}

/**
 * The one button «Учить»: a mix of everything the player has chosen at school. Each subject weighs as much as there is to do in it now and
 * as the player wants of it; one of them is drawn. The draw changes only when a round is over, so the button keeps its word.
 * What depends on what is strict: no signs before the talk about them.
 */
object Course {
    private const val PLAIN = 46
    /** One or two signs aren't worth a round of their own: they come along with the next row. */
    private const val WORTH = 4

    // the weights; a thing to repeat adds DUE for every sign or word
    private const val TALK = 3f
    /** The talk that signs are waiting for. */
    private const val GATE = 6f
    private const val NEW = 2f
    private const val DUE = .5f
    /** The same thing twice in a row is dull. */
    private const val AGAIN = .35f

    /** The lesson that has to come before these signs. */
    fun gate(a: Alphabet, k: KanaKind): String = if (a == Alphabet.KATAKANA) "katakana" else when (k) { KanaKind.PLAIN -> "hiragana"; KanaKind.VOICED -> "voiced"; KanaKind.SMALL -> "combos" }
    /** May new signs like this be learnt? With the lessons switched off nothing stands before them. */
    fun open(x: Sign, s: Save): Boolean = !s.learns(Strand.IDEAS) || gate(x.alphabet, x.kind) in s.lessons

    private class Way(val strand: Strand, val task: Task, val due: Int, val weight: Float)

    fun next(s: Save, now: Long): Task {
        if (Tutorial.step(s) == Tutorial.Step.KANA) return Task.Signs(Alphabet.HIRAGANA, Kana.nextRow(Alphabet.HIRAGANA, s).take(Tutorial.FIRST_SIGNS), 0)
        val ways = Strand.entries.mapNotNull { if (s.learns(it)) way(it, s, now, alone = false) else null }
        if (ways.isEmpty()) return spare(s)
        // a whole round of old things is waiting: memory doesn't, so the draw is only between such subjects. But every fourth round is open to
        // everything: with many words there is always something to repeat, and the last signs would wait for ever
        val lot = if (s.rounds % 4 == 3) ways else ways.filter { it.due >= Balance.ROUND }.ifEmpty { ways }
        val weights = lot.map { it.weight * s.pace(it.strand).weight * if (it.strand == s.last) AGAIN else 1f }
        var x = Random(s.rounds * 7919 + 5).nextFloat() * weights.sum()
        for ((i, w) in lot.withIndex()) { x -= weights[i]; if (x < 0) return w.task }
        return lot.last().task
    }

    /** One subject by itself, from the school; null — there is nothing in it now. */
    fun only(k: Strand, s: Save, now: Long): Task? = way(k, s, now, alone = true)?.task ?: when (k) {
        Strand.IDEAS, Strand.GRAMMAR -> null
        else -> Task.Early(k).takeIf { any(k, s) }
    }
    /** Is anything of the subject known already? */
    private fun any(k: Strand, s: Save): Boolean = when (k) { Strand.WORDS -> s.words.isNotEmpty(); Strand.KANJI -> s.kanji.isNotEmpty(); Strand.IDEAS, Strand.GRAMMAR -> false; else -> Kana.any(k.alphabet!!, s) }
    /** The plain hiragana goes before the words and the kanji, if it is learnt at all. */
    private fun early(s: Save) = s.learns(Strand.HIRAGANA) && Kana.plain(Alphabet.HIRAGANA).any { it.text !in s.signs }

    /** What there is to do in a subject. [alone] — it is asked for by itself: the order between the subjects doesn't matter. */
    private fun way(k: Strand, s: Save, now: Long, alone: Boolean): Way? = when (k) {
        Strand.IDEAS, Strand.GRAMMAR -> Lessons.next(s, k)?.let { l -> Way(k, Task.Talk(l), 0, if (Alphabet.entries.any { s.learns(it.strand) && Kana.waits(it, s) == l.id } || s.learns(Strand.KANJI) && Glyphs.waits(s) == l.id) GATE else TALK) }
        Strand.HIRAGANA, Strand.KATAKANA -> {
            val a = k.alphabet!!
            val due = Kana.due(a, s, now).size
            // katakana comes when there is nothing new in hiragana
            val first = a == Alphabet.HIRAGANA || alone || !s.learns(Strand.HIRAGANA) || Kana.nextRow(Alphabet.HIRAGANA, s).isEmpty()
            val row = if (!first || due >= Balance.ROUND || Kana.shaky(a, s) >= Balance.SHAKY_MAX) emptyList() else Kana.nextRow(a, s)
            if (row.isEmpty() && due < (if (alone) 1 else WORTH)) null else Way(k, Task.Signs(a, row, due), due, (if (row.isEmpty()) 0f else NEW) + due * DUE)
        }
        Strand.WORDS -> {
            val due = Study.pool(s).count { (s.words[it.id]?.due ?: Long.MAX_VALUE) <= now }
            val room = Study.room(s)
            val early = !alone && early(s)
            if (due == 0 && (!room || early)) null else Way(k, Task.Words(room, due), due, (if (room && !early) NEW else 0f) + due * DUE)
        }
        Strand.KANJI -> {
            val due = Glyphs.due(s, now).size
            val row = if (due >= Balance.ROUND || Glyphs.shaky(s) >= Balance.SHAKY_MAX || !alone && early(s)) emptyList() else Glyphs.nextRow(s)
            if (row.isEmpty() && due < (if (alone) 1 else WORTH)) null else Way(k, Task.Kanji(row, due), due, (if (row.isEmpty()) 0f else NEW) + due * DUE)
        }
    }

    /** The head is full, nothing is due: something at least. */
    private fun spare(s: Save): Task {
        if (s.learns(Strand.WORDS) && Study.room(s)) return Task.Words(true, 0)
        val known = listOf(Strand.WORDS, Strand.KANJI, Strand.HIRAGANA, Strand.KATAKANA).filter { s.learns(it) && any(it, s) }
        // not the same as the last time, if there is a choice
        val lot = known.filter { it != s.last }.ifEmpty { known }
        return if (lot.isEmpty()) Task.Rest else Task.Early(lot[s.rounds % lot.size])
    }
}
/** null — the subject is not an alphabet. */
val Strand.alphabet: Alphabet? get() = when (this) { Strand.HIRAGANA -> Alphabet.HIRAGANA; Strand.KATAKANA -> Alphabet.KATAKANA; else -> null }
val Alphabet.strand: Strand get() = if (this == Alphabet.HIRAGANA) Strand.HIRAGANA else Strand.KATAKANA
