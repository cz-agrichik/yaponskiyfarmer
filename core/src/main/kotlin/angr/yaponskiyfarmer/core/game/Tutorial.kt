package angr.yaponskiyfarmer.core.game

/**
 * «Первые шаги»: grandma shows the farm. A step is done when the thing itself is done — not when a button in the lesson is pressed;
 * what was done ahead of time counts at once. [note] — there is nothing to do, only «Понятно».
 */
object Tutorial {
    enum class Step(val reward: Int, val note: Boolean = false) {
        SOW(1), KANA(2), RAIN(2), HARVEST(3), SELL(2), OPEN(2), LEARN(2), BOOKS(0, note = true), HELP(3), GOAL(0, note = true)
    }
    /** Where the arrow points. */
    enum class Target { EMPTY_PLOT, RIPE_PLOT, CLOSED_PLOT, KANA, LEARN, RAIN, SELL, BOOKS, HELP, WORDS }

    /** Save.tutorial: not offered yet / passed or skipped; between them — the step's number. */
    const val NEW = -1
    const val OVER = 100
    /** Questions in the first round of words, signs in the first round of the alphabet. */
    const val FIRST_ROUND = 4
    const val FIRST_SIGNS = 2

    fun step(s: Save): Step? = Step.entries.getOrNull(s.tutorial)

    private fun done(step: Step, s: Save, now: Long): Boolean {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.SOW -> s.harvests > 0 || Look.EMPTY !in looks
            Step.KANA -> s.signs.isNotEmpty()
            Step.LEARN -> s.words.isNotEmpty()
            Step.RAIN -> s.rains > 0 || s.harvests > 0 || (Look.GROWING !in looks && Look.RIPE in looks)   // got ripe by itself — no rain needed
            Step.HARVEST -> s.harvests > 0 && Look.RIPE !in looks
            Step.SELL -> s.sold > 0
            Step.OPEN -> s.bought > 0
            Step.HELP -> s.helpSeen
            Step.BOOKS, Step.GOAL -> false
        }
    }

    /** Counts the steps that are done and pays for each once. */
    fun advance(save: Save, now: Long): Save {
        var s = save
        while (true) {
            val step = step(s) ?: return s
            if (step.note || !done(step, s, now)) return s
            s = pass(s)
        }
    }

    /** «Понятно» on a note. */
    fun understood(s: Save, now: Long): Save = if (step(s)?.note == true) advance(pass(s), now) else s

    private fun pass(s: Save): Save {
        val step = step(s)!!
        val pay = if (step.ordinal >= s.tutorialPaid) step.reward else 0
        val next = step.ordinal + 1
        return s.copy(koto = s.koto + pay, tutorialPaid = maxOf(s.tutorialPaid, next), tutorial = if (next < Step.entries.size) next else OVER)
    }

    fun start(s: Save, now: Long) = advance(s.copy(tutorial = 0), now)
    fun skip(s: Save) = s.copy(tutorial = OVER)

    fun target(s: Save, now: Long): Target? = when (step(s)) {
        Step.SOW -> Target.EMPTY_PLOT
        Step.KANA -> Target.KANA
        Step.LEARN -> Target.LEARN
        Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) Target.KANA else if (Farm.growing(s, now) == 0) Target.EMPTY_PLOT else Target.RAIN
        Step.HARVEST -> if (s.plots.indices.any { Farm.look(s, it, now) == Look.RIPE }) Target.RIPE_PLOT else if (Farm.growing(s, now) == 0) Target.EMPTY_PLOT else null
        Step.SELL -> if (s.rice > 0) Target.SELL else null
        Step.OPEN -> if (s.koto >= Balance.plotKoto(s.bought) || s.coins >= Balance.plotCoins(s.bought)) Target.CLOSED_PLOT else Target.KANA
        Step.BOOKS -> Target.BOOKS
        Step.HELP -> Target.HELP
        Step.GOAL -> Target.WORDS
        null -> null
    }

    /** The square the arrow stands on: the nearest of its kind to the middle of the field. */
    fun square(s: Save, t: Target?, now: Long): Int? {
        val look = when (t) { Target.EMPTY_PLOT -> Look.EMPTY; Target.RIPE_PLOT -> Look.RIPE; Target.CLOSED_PLOT -> Look.CLOSED; else -> return null }
        return s.plots.indices.filter { Farm.look(s, it, now) == look }.minByOrNull { val u = it % Field.SIZE - 2.6; val v = it / Field.SIZE - 2.5; u * u + v * v }
    }
}
