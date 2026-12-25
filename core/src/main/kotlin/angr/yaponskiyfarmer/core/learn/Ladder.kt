package angr.yaponskiyfarmer.core.learn

import angr.yaponskiyfarmer.core.game.Balance

/**
 * The way of a sign, kana or kanji the same — the player's own rules, to the letter:
 *   0 → 1  it is shown, once;
 *   1 → 2  it is traced over the grey one; here it comes back whenever it falls down to 1;
 *   2, 3   it is written from memory, by its sound and meaning, with lives (Balance.lives): a slip takes one and gives the line of the stroke
 *          (a sign of one stroke gives nothing, there it is just another try). Without a slip → 4; with slips, but to the end → 3; no lives left — from 2 to 1, from 3 to 2;
 *   4      learnt for good.
 */
object Ladder {
    const val SHOWN = 1
    const val TRACED = 2
    const val SHAKY = 3
    const val LEARNT = Balance.LEARNT

    /** The level after a try from memory. */
    fun after(level: Int, done: Boolean, slips: Int): Int = if (!done) level - 1 else if (slips == 0) LEARNT else SHAKY
}
