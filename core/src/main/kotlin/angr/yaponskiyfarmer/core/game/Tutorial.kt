package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.learn.Strand

/**
 * «Первые шаги»: grandma shows the farm. A step is done when the thing itself is done — not when a button in the lesson is pressed;
 * what was done ahead of time counts at once. [note] — there is nothing to do, only «Понятно».
 */
object Tutorial {
    enum class Step(val reward: Int, val note: Boolean = false) {
        SOW(1), SCHOOL(2), KANA(2), RAIN(2), HARVEST(3), ORDER(2), LAND(1), BUILD(1), MISSION(0, note = true), PLAN(0, note = true), HELP(3), GOAL(0, note = true)
    }
    /** Where the arrow points. */
    enum class Target { EMPTY_PLOT, RIPE_PLOT, CLOSED_PLOT, BARE_PLOT, STUDY, RAIN, ORDERS, MISSION, SCHOOL, HELP }

    /** Save.tutorial: not offered yet / passed or skipped; between them — the step's number. */
    const val NEW = -1
    const val OVER = 100
    /** The lesson after which the first letters may come. */
    const val FIRST_LESSON = "hiragana"
    /** Signs in the first round of the alphabet. */
    const val FIRST_SIGNS = 2

    fun step(s: Save): Step? = Step.entries.getOrNull(s.tutorial)

    private fun done(step: Step, s: Save, now: Long): Boolean {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.SOW -> s.harvests > 0 || Look.EMPTY !in looks
            // a new game after the player has chosen what to study: what isn't studied isn't asked
            Step.SCHOOL -> FIRST_LESSON in s.lessons || !s.learns(Strand.IDEAS)
            Step.KANA -> s.signs.isNotEmpty() || !s.learns(Strand.HIRAGANA)
            Step.RAIN -> s.rains > 0 || s.harvests > 0 || (Look.GROWING !in looks && Look.RIPE in looks)   // got ripe by itself — no rain needed
            Step.HARVEST -> s.harvests > 0 && Look.RIPE !in looks
            Step.ORDER -> s.deliveries > 0
            Step.LAND -> s.bought > 0
            Step.BUILD -> s.plots.count { it.bed != null } > Balance.START_PLOTS
            Step.HELP -> s.helpSeen
            Step.MISSION, Step.PLAN, Step.GOAL -> false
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
        Step.SCHOOL, Step.KANA -> Target.STUDY
        Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) Target.STUDY else if (Farm.growing(s, now) == 0) Target.EMPTY_PLOT else Target.RAIN
        Step.HARVEST -> field(s, now)
        Step.ORDER -> if (s.orders.any { Orders.ready(s, it, now) }) Target.ORDERS else field(s, now)
        Step.LAND -> if (s.koto >= Balance.landKoto(s.bought) || s.coins >= Balance.landCoins(s.bought)) Target.CLOSED_PLOT else Target.STUDY
        Step.BUILD -> when {
            s.plots.none { it.open && it.bed == null } -> Target.CLOSED_PLOT   // a bed was sold and the land is all taken — or none was bought
            s.coins >= Crop.RICE.bed -> Target.BARE_PLOT
            s.orders.any { Orders.ready(s, it, now) } -> Target.ORDERS
            else -> field(s, now)
        }
        Step.MISSION -> Target.MISSION
        Step.PLAN -> Target.SCHOOL
        Step.HELP -> Target.HELP
        Step.GOAL -> null
        null -> null
    }

    /** The work on the field: harvest, sow — or wait. */
    private fun field(s: Save, now: Long): Target? {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return if (Look.RIPE in looks) Target.RIPE_PLOT else if (Look.EMPTY in looks) Target.EMPTY_PLOT else null
    }

    /** The square the arrow stands on: the nearest of its kind to the middle of the field. */
    fun square(s: Save, t: Target?, now: Long): Int? {
        val look = when (t) { Target.EMPTY_PLOT -> Look.EMPTY; Target.RIPE_PLOT -> Look.RIPE; Target.CLOSED_PLOT -> Look.CLOSED; Target.BARE_PLOT -> Look.BARE; else -> return null }
        return s.plots.indices.filter { Farm.look(s, it, now) == look }.minByOrNull { val u = it % Field.SIZE - 2.6; val v = it / Field.SIZE - 2.5; u * u + v * v }
    }
}
