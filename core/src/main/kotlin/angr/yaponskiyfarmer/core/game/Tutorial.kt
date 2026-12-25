package angr.yaponskiyfarmer.core.game


/**
 * «Первые шаги»: grandma shows the farm — where to press, and nothing else. No studying here: of the school there is only meeting the
 * teacher, and the first lesson comes when all this is over, with the button «Учить». A step is done when the thing itself is done — not when a button in the lesson is pressed;
 * what was done ahead of time counts at once. [note] — there is nothing to do, only «Понятно».
 */
object Tutorial {
    enum class Step(val reward: Int, val note: Boolean = false) {
        MEET(0), RAIN(15), HARVEST(15), SOW(5), ORDER(10), LAND(5), SHOP(5), MISSION(0, note = true), HELP(15), GOAL(0, note = true)
    }
    /** Where the arrow points. */
    enum class Target { RIPE_PLOT, CLOSED_PLOT, BARE_PLOT, STUDY, RAIN, ORDERS, MISSION, SCHOOL, HELP }

    /** Save.tutorial: not offered yet / passed or skipped; between them — the step's number. */
    const val NEW = -1
    const val OVER = 100

    fun step(s: Save): Step? = Step.entries.getOrNull(s.tutorial)

    private fun done(step: Step, s: Save, now: Long): Boolean {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.MEET -> s.met
            Step.RAIN -> s.rains > 0
            Step.HARVEST -> s.harvests > 0 && Look.RIPE !in looks
            Step.SOW -> Look.BARE !in looks
            Step.ORDER -> s.deliveries > 0
            Step.LAND -> s.bought > 0
            Step.SHOP -> Look.BARE !in looks
            Step.HELP -> s.helpSeen
            Step.MISSION, Step.GOAL -> false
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
        Step.MEET -> Target.SCHOOL
        Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) Target.STUDY else if (Farm.growing(s, now) == 0) field(s, now) else Target.RAIN
        Step.HARVEST -> field(s, now)
        Step.SOW, Step.SHOP -> field(s, now)
        Step.ORDER -> if (s.orders.any { Orders.ready(s, it, now) }) Target.ORDERS else field(s, now)
        Step.LAND -> if (s.koto >= s.landKoto || s.coins >= s.landCoins) Target.CLOSED_PLOT else Target.STUDY
        Step.MISSION -> Target.MISSION
        Step.HELP -> Target.HELP
        Step.GOAL -> Target.STUDY
        null -> null
    }

    /** The work on the field: harvest, sow — or wait. */
    private fun field(s: Save, now: Long): Target? {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return if (Look.RIPE in looks) Target.RIPE_PLOT else if (Look.BARE in looks) Target.BARE_PLOT else null
    }

    /** The square the arrow stands on: the nearest of its kind to the middle of the field. */
    fun square(s: Save, t: Target?, now: Long): Int? {
        val look = when (t) { Target.RIPE_PLOT -> Look.RIPE; Target.CLOSED_PLOT -> Look.CLOSED; Target.BARE_PLOT -> Look.BARE; else -> return null }
        return s.plots.indices.filter { Farm.look(s, it, now) == look }.minByOrNull { val u = it % Field.SIZE - 2.6; val v = it / Field.SIZE - 2.5; u * u + v * v }
    }
}
