package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.Tongue
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons
import kotlin.random.Random

/** How much of a subject the player wants. */
enum class Pace(val weight: Float) { OFF(0f), NORMAL(1f), MORE(2.5f) }

/** The kinds of cards; the two alphabets are one. */
enum class Kin(vararg val strands: Strand) {
    LETTERS(Strand.HIRAGANA, Strand.KATAKANA), WORDS(Strand.WORDS), PHRASES(Strand.PATTERNS), KANJI(Strand.KANJI);
    companion object { fun of(k: Strand) = entries.first { k in it.strands } }
}

/** What to study now. */
sealed interface Task {
    /** A lesson at school, a talk with the teacher: it stands apart from the rounds. */
    class Talk(val lesson: Lesson) : Task
    /** A round of everything together. What is in play now: [signs] (kana and kanji), [words], [patterns]; [fresh] — the subjects something new may come from. */
    class Mix(val subjects: List<Strand>, val signs: List<String>, val words: Int, val patterns: Int, val fresh: List<Strand>) : Task
    /** All that was chosen is learnt. */
    data object Rest : Task
}

/**
 * The one button «Учить». There are no rounds of letters or of words: every round is a mix of all the subjects the player has chosen at school — signs,
 * words, kanji, sentences. Until a thing is learnt it is in play, and only so many are in play at once. Only the lessons go by themselves, between the rounds.
 * A lesson explains what practice alone won't, so it stands before the signs and the words it is about (Gates). It comes when we run into that,
 * or when enough has been practised since the last one. What exactly is new next time nobody has written down: Ways. The draw changes only when a round or a lesson is over, so the button keeps its word.
 */
object Course {
    /** Between the talks that may come now. First — about what: the more talks a subject still has, the likelier, so grammar and the rest go side by side and end together. Then — which: the one we are on the way to is wanted more. */
    private fun choose(talks: List<Lesson>, s: Save, rnd: Random): Lesson {
        val kinds = talks.groupBy { it.strand }.toList()
        val l = kinds[pick(kinds.map { (k, _) -> s.pace(k).weight * Lessons.all.count { it.strand == k && it.id !in s.lessons } }, rnd)].second
        return l[pick(l.map { x -> Ways.of(s).want(x.item).let { it * it } }, rnd)]
    }

    /** Signs, words, kanji and patterns learnt for good — the units the lessons are counted by. */
    fun units(s: Save): Int = listOf(s.signs, s.words, s.kanji, s.patterns).sumOf { m -> m.count { it.value.learnt } }

    /**
     * How likely a lesson is now, 0…1: nothing at first, then the more has been learnt since the last one, the likelier — on the whole one to
     * Balance.UNITS_PER_LESSON. The more of the new words are waiting for lessons, the shorter the way: half of it when all of them are.
     */
    fun chance(s: Save): Float {
        val waiting = Study.waiting(s).size; val free = Study.ready(s).size
        val stopped = if (waiting == 0) 0f else waiting / (waiting + free).toFloat()
        val pace = listOf(Strand.IDEAS, Strand.GRAMMAR).filter { s.learns(it) }.maxOfOrNull { s.pace(it).weight } ?: return 0f
        val way = (units(s) - s.lessonAt) * pace / (Balance.UNITS_PER_LESSON * (1 - stopped / 2))
        return ((way - .75f) * 2).coerceIn(0f, 1f)
    }

    private var last: Triple<Save, Task, String>? = null
    fun next(s: Save): Task {
        // the farm asks after every harvest: what is to be learnt doesn't change by that
        last?.let { (x, t, code) -> if (code == Tongue.code && Ways.same(x, s) && x.met == s.met && x.rounds == s.rounds && x.lessonAt == s.lessonAt && x.letters == s.letters) return t }
        return draw(s).also { last = Triple(s, it, Tongue.code) }
    }
    private fun draw(s: Save): Task {
        if (!s.met) return Task.Talk(Lessons.hello)   // first of all — who teaches here
        val rnd = Random(s.rounds * 7919 + 5)
        val mix = mix(Strand.entries.filter { s.learns(it) }, s)
        val talks = Lessons.ready(s)
        // two lessons in a row — only when there is nothing to practise between them
        val talk = (if (mix == null || units(s) > s.lessonAt) stuck(s) else null) ?: when {
            talks.isEmpty() -> null
            mix == null || waited(s) || rnd.nextFloat() < chance(s) -> choose(talks, s, rnd)
            else -> null
        }
        return if (talk != null) Task.Talk(talk) else mix ?: Task.Rest
    }

    /** We have run into something: there is room for a new letter or word, but none may come without a lesson. Then the lesson comes at once. */
    private fun stuck(s: Save): Lesson? = blocked(Kin.LETTERS, s) ?: blocked(Kin.WORDS, s)
    private fun blocked(k: Kin, s: Save): Lesson? {
        val w = Ways.of(s); val l = k.strands.filter { s.learns(it) && room(it, s) > 0 }.flatMap { items(it, s) }
        return if (l.isNotEmpty() && w.ready(l).isEmpty()) w.lesson(l)?.let { Lessons.byId.getValue(it.key) } else null
    }
    /** Nothing but a lesson is between us and the kanji or the nearest goal: it is time for one, but not right after another. Which one — the draw says, and that one is the likeliest. */
    private fun waited(s: Save): Boolean = units(s) - s.lessonAt >= Balance.UNITS_AT_LEAST && (blocked(Kin.KANJI, s) != null || Ways.of(s).let { w -> w.goals.firstOrNull()?.let { g -> w.way(g).let { x -> x.more == 0 && x.items.all { it.sort == Sort.LESSON } } } == true })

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
        return Task.Mix(l, Kana.all.map { it.text }.filter { it in of(Strand.HIRAGANA) || it in of(Strand.KATAKANA) } + Glyphs.all.map { it.text }.filter { it in of(Strand.KANJI) }, of(Strand.WORDS).size, of(Strand.PATTERNS).size, fresh)
    }

    /** How often each kind comes in a round of these subjects, one against another; 0 — only when there is nothing else. */
    fun shares(s: Save, subjects: List<Strand>): Map<Kin, Float> {
        val kins = Kin.entries.filter { k -> k.strands.any { it in subjects } }
        val (letters, words) = if (Kin.LETTERS in kins) Balance.lettersToWords(s.signs.count { it.value.learnt }) else 0f to 1f
        val aside = if (Kin.LETTERS in kins && words == 0f) 0f else letters + words
        return kins.associateWith { k -> (if (kins.size == 1) 1f else when (k) { Kin.LETTERS -> letters; Kin.WORDS -> words; Kin.PHRASES -> aside / Balance.PER_PHRASE; Kin.KANJI -> aside / Balance.PER_KANJI }) * k.strands.filter { it in subjects }.maxOf { s.pace(it).weight }.coerceAtLeast(.1f) }
    }

    /** What is in play in a subject: met, but not learnt yet. */
    fun play(k: Strand, s: Save): Map<String, WordState> = when (k) {
        Strand.HIRAGANA, Strand.KATAKANA -> s.signs.filter { (t, w) -> !w.learnt && Kana.byText[t]?.alphabet == k.alphabet }
        // a word met before its letters were learnt (that was so once) waits for them
        Strand.WORDS -> s.words.filterValues { !it.learnt }.let { m -> if (m.isEmpty()) m else Study.pool(s).filter { it.id in m && Kana.written(it.kana, s) }.map { it.id }.toSet().let { p -> m.filterKeys { it in p } } }
        Strand.KANJI -> s.kanji.filterValues { !it.learnt }
        Strand.PATTERNS -> s.patterns.filter { (t, w) -> !w.learnt && Patterns.byId[t].let { it != null && Gates.shut(it, s) == null } }
        Strand.IDEAS, Strand.GRAMMAR -> emptyMap()
    }

    /** How many more things of the subject may enter the play. The two alphabets share one limit. */
    fun room(k: Strand, s: Save): Int = when (k) {
        Strand.HIRAGANA, Strand.KATAKANA -> s.letters - s.signs.count { !it.value.learnt }
        Strand.WORDS -> Balance.PLAY_WORDS - play(k, s).size
        Strand.KANJI -> Balance.PLAY_KANJI - play(k, s).size
        Strand.PATTERNS -> Balance.PLAY_PATTERNS - play(k, s).size
        Strand.IDEAS, Strand.GRAMMAR -> 0
    }

    /** What a subject consists of: what of it may come now, and when, is the business of Ways. */
    fun items(k: Strand, s: Save): List<Item> = if (k == Strand.WORDS) Study.pool(s).map { it.item } else Ways.all.filter { it.strand == k && it.sort != Sort.LESSON }

    /** The card that shows the next new thing of the subject; null — there is none, or it has to wait. The two alphabets choose together: one new letter for both. */
    fun fresh(k: Strand, s: Save, subjects: List<Strand>): Card? {
        if (k == Strand.WORDS) return Study.next(s)?.let { WordCard.Intro(it) }
        val x = Ways.of(s).next((if (k.alphabet == null) listOf(k) else Kin.LETTERS.strands.filter { it in subjects }).flatMap { items(it, s) })?.takeIf { it.strand == k } ?: return null
        return when (x.sort) {
            Sort.SIGN -> Kana.byText.getValue(x.key).let { SignCard.Meet(it, Kana.example(it, s)) }
            Sort.KANJI -> GlyphCard.Meet(Glyphs.byText.getValue(x.key))
            Sort.PATTERN -> PhraseCard.Show(PhraseDealer(Random(s.seed + s.rounds), s).phrase(Patterns.byId.getValue(x.key)))
            else -> null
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
