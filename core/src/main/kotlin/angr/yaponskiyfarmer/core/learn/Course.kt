package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Need
import kotlin.random.Random

/** How much of a subject the player wants. */
enum class Pace(val weight: Float) { OFF(0f), NORMAL(1f), MORE(2.5f) }

/** The kinds of cards; the two alphabets are one. */
enum class Kin(vararg val strands: Strand) {
    LETTERS(Strand.HIRAGANA, Strand.KATAKANA), WORDS(Strand.WORDS), PHRASES(Strand.GRAMMAR), KANJI(Strand.KANJI);
    companion object { fun of(k: Strand) = entries.first { k in it.strands } }
}

/** What to study now. */
sealed interface Task {
    /** A lesson at school, a talk with the teacher: it stands apart from the rounds. */
    class Talk(val lesson: Lesson) : Task
    /** A round of everything together. What is in play now: [signs] (kana and kanji), [words], [phrases]; [fresh] — the subjects something new may come from. */
    class Mix(val subjects: List<Strand>, val signs: List<String>, val words: Int, val phrases: Int, val fresh: List<Strand>) : Task
    /** All that was chosen is learnt. */
    data object Rest : Task
}

/**
 * The one button «Учить». There are no rounds of letters or of words: every round is a mix of all the subjects the player has chosen at school — signs,
 * words, kanji, sentences. Until a thing is learnt it is in play, and only so many are in play at once. Only the lessons go by themselves, between the rounds.
 * A lesson explains what practice alone won't, so it stands before the signs and the words it is about (Gates). It comes when we run into that,
 * or when enough has been practised since the last one. The draw changes only when a round or a lesson is over, so the button keeps its word.
 */
object Course {
    /** Between the talks of a kind: grammar is what the lessons are for. */
    private fun weight(l: Lesson, s: Save) = s.pace(l.strand).weight * if (l.strand == Strand.GRAMMAR) 2 else 1

    /** Signs, words and kanji learnt for good — the units the lessons are counted by. */
    fun units(s: Save): Int = s.signs.count { it.value.learnt } + s.words.count { it.value.learnt } + s.kanji.count { it.value.learnt }

    /**
     * How likely a lesson is now, 0…1: nothing at first, then the more has been learnt since the last one, the likelier — on the whole one to
     * Balance.UNITS_PER_LESSON. The more of the new words are waiting for lessons, the shorter the way: half of it when all of them are.
     */
    fun chance(s: Save): Float {
        val waiting = Study.waiting(s).size; val free = Study.fresh(s, Int.MAX_VALUE).size
        val stopped = if (waiting == 0) 0f else waiting / (waiting + free).toFloat()
        val pace = listOf(Strand.IDEAS, Strand.GRAMMAR).filter { s.learns(it) }.maxOfOrNull { s.pace(it).weight } ?: return 0f
        val way = (units(s) - s.lessonAt) * pace / (Balance.UNITS_PER_LESSON * (1 - stopped / 2))
        return ((way - .75f) * 2).coerceIn(0f, 1f)
    }

    fun next(s: Save): Task {
        if (!s.met) return Task.Talk(Lessons.hello)   // first of all — who teaches here
        val rnd = Random(s.rounds * 7919 + 5)
        val mix = mix(Strand.entries.filter { s.learns(it) }, s)
        val talks = listOf(Strand.IDEAS, Strand.GRAMMAR).filter { s.learns(it) }.mapNotNull { Lessons.next(s, it) }
        // two lessons in a row — only when there is nothing to practise between them
        val talk = (if (mix == null || units(s) > s.lessonAt) stuck(s) else null) ?: when {
            talks.isEmpty() -> null
            mix == null || rnd.nextFloat() < chance(s) -> talks[pick(talks.map { weight(it, s) }, rnd)]
            else -> null
        }
        return if (talk != null) Task.Talk(talk) else mix ?: Task.Rest
    }

    /** We have run into something: a new sign, word or kanji could come now, but nothing of its kind may without a lesson. Then the lesson comes at once. */
    private fun stuck(s: Save): Lesson? {
        val gates = ArrayList<Lesson>()
        if (s.learns(Strand.HIRAGANA) && room(Strand.HIRAGANA, s) > 0) Kana.waits(Alphabet.HIRAGANA, s)?.let { gates += Lessons.byId.getValue(it) }
        if (s.learns(Strand.KATAKANA) && Kana.grounded(s) && room(Strand.KATAKANA, s) > 0) Kana.waits(Alphabet.KATAKANA, s)?.let { gates += Lessons.byId.getValue(it) }
        if (s.learns(Strand.WORDS) && room(Strand.WORDS, s) > 0 && Study.fresh(s, 1).isEmpty()) Study.waiting(s).firstOrNull()?.let { gates += Gates.shut(it, s)!! }
        if (s.learns(Strand.KANJI) && room(Strand.KANJI, s) > 0) Glyphs.waits(s)?.let { gates += Lessons.byId.getValue(it) }
        return gates.firstNotNullOfOrNull { way(it, s) }
    }
    /** The lesson itself or the one that goes before it; null — it isn't lessons that are missing. */
    private fun way(l: Lesson, s: Save): Lesson? = if (l.open(s)) l else l.needs.filterIsInstance<Need.Lesson>().filter { !it.met(s) }.firstNotNullOfOrNull { way(Lessons.byId.getValue(it.id), s) }

    /** One subject by itself, from the school; null — there is nothing in it now. */
    fun only(k: Strand, s: Save): Task? = when (k) {
        Strand.IDEAS, Strand.GRAMMAR -> Lessons.next(s, k)?.let { Task.Talk(it) }
        else -> null
    } ?: mix(listOf(k), s)

    /** A round of these subjects; null — nothing in them is in play and nothing can enter. */
    private fun mix(l: List<Strand>, s: Save): Task.Mix? {
        val play = l.associateWith { play(it, s).keys }
        val fresh = l.filter { room(it, s) > 0 && fresh(it, s, l) != null }
        if (fresh.isEmpty() && play.values.all { it.isEmpty() }) return null
        fun of(k: Strand) = play[k].orEmpty()
        val kana = Alphabet.entries.flatMap { a -> of(a.strand).let { p -> Kana.order.getValue(a).filter { it.text in p } } }.map { it.text }
        return Task.Mix(l, kana + Glyphs.all.filter { it.text in of(Strand.KANJI) }.map { it.text }, of(Strand.WORDS).size, of(Strand.GRAMMAR).size, fresh)
    }

    /** How often each kind comes in a round of these subjects, one against another; 0 — only when there is nothing else. */
    fun shares(s: Save, subjects: List<Strand>): Map<Kin, Float> {
        val kins = Kin.entries.filter { k -> k.strands.any { it in subjects } }
        val (letters, words) = if (Kin.LETTERS in kins) Balance.lettersToWords(s.signs.count { it.value.learnt }) else 0f to 1f
        val aside = if (Kin.LETTERS in kins && words == 0f) 0f else (letters + words) / Balance.ASIDE
        return kins.associateWith { k -> (if (kins.size == 1) 1f else when (k) { Kin.LETTERS -> letters; Kin.WORDS -> words; else -> aside }) * k.strands.filter { it in subjects }.maxOf { s.pace(it).weight }.coerceAtLeast(.1f) }
    }

    /** What is in play in a subject: met, but not learnt yet. */
    fun play(k: Strand, s: Save): Map<String, WordState> = when (k) {
        Strand.HIRAGANA, Strand.KATAKANA -> s.signs.filter { (t, w) -> !w.learnt && Kana.byText[t]?.alphabet == k.alphabet }
        // a word met before its letters were learnt (that was so once) waits for them
        Strand.WORDS -> s.words.filterValues { !it.learnt }.let { m -> if (m.isEmpty()) m else Study.pool(s).filter { it.id in m && Kana.written(it.kana, s) }.map { it.id }.toSet().let { p -> m.filterKeys { it in p } } }
        Strand.KANJI -> s.kanji.filterValues { !it.learnt }
        Strand.GRAMMAR -> s.phrases.filter { (t, w) -> !w.learnt && Phrases.byId[t]?.let { Phrases.open(it, s) } == true }
        Strand.IDEAS -> emptyMap()
    }

    /** How many more things of the subject may enter the play. The two alphabets share one limit. */
    fun room(k: Strand, s: Save): Int = when (k) {
        Strand.HIRAGANA, Strand.KATAKANA -> s.letters - s.signs.count { !it.value.learnt }
        Strand.WORDS -> Balance.PLAY_WORDS - play(k, s).size
        Strand.KANJI -> Balance.PLAY_KANJI - play(k, s).size
        Strand.GRAMMAR -> Balance.PLAY_PHRASES - play(k, s).size
        Strand.IDEAS -> 0
    }

    /** The card that shows the next new thing of the subject; null — there is none, or it has to wait. In a round of this subject alone the order between the subjects doesn't matter. */
    fun fresh(k: Strand, s: Save, subjects: List<Strand>): Card? {
        val alone = subjects.size == 1
        return when (k) {
            Strand.HIRAGANA -> Kana.next(Alphabet.HIRAGANA, s, 1).firstOrNull()?.let { SignCard.Meet(it, Kana.example(it, s)) }
            Strand.KATAKANA -> if (!alone && !Kana.grounded(s)) null else Kana.next(Alphabet.KATAKANA, s, 1).firstOrNull()?.let { SignCard.Meet(it, Kana.example(it, s)) }
            Strand.WORDS -> Study.fresh(s, 1).firstOrNull()?.let { WordCard.Intro(it) }
            Strand.KANJI -> if (!alone && s.learns(Strand.HIRAGANA) && Kana.of(Alphabet.HIRAGANA).count { it.text in s.signs } < Balance.KANJI_AFTER) null else Glyphs.next(s)?.let { GlyphCard.Meet(it) }
            Strand.GRAMMAR -> Phrases.fresh(s, 1).firstOrNull()?.let { PhraseCard.Show(it) }
            Strand.IDEAS -> null
        }
    }

    private fun pick(weights: List<Float>, rnd: Random): Int {
        var x = rnd.nextFloat() * weights.sum()
        for ((i, w) in weights.withIndex()) { x -= w; if (x < 0) return i }
        return weights.size - 1
    }
}
/** null — the subject is not an alphabet. */
val Strand.alphabet: Alphabet? get() = when (this) { Strand.HIRAGANA -> Alphabet.HIRAGANA; Strand.KATAKANA -> Alphabet.KATAKANA; else -> null }
val Alphabet.strand: Strand get() = if (this == Alphabet.HIRAGANA) Strand.HIRAGANA else Strand.KATAKANA
