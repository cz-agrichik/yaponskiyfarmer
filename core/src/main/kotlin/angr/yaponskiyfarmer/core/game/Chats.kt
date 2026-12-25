package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.Data

/** Something to ask about. [after] — the level of friendship it takes. The [lines] are said one after another. */
class Chat(val id: String, val who: Neighbour, val after: Int, val question: String, val lines: List<Line>) { class Line(val mine: Boolean, val text: String) }

/** Small talk in the village. No lessons and no prizes in it, only people; the better they know the player, the more they tell. */
object Chats {
    val all: List<Chat> by lazy {
        Data.sections("village/chats.txt").map { (head, lines) ->
            val (id, who, after, question) = head.split(';', limit = 4).map { it.trim() }
            Chat(id, Neighbour.valueOf(who), after.toInt(), question, lines.map { l -> require(l.startsWith(": ") || l.startsWith("> ")) { "Не понимаю строку в $id: $l" }; Chat.Line(l[0] == '>', l.drop(2)) })
        }
    }
    private fun ready(s: Save, c: Chat) = c.after <= Neighbours.level(s, c.who) || c.id in s.heard   // what was told once can always be asked again
    fun open(s: Save, who: Neighbour) = all.filter { it.who == who && ready(s, it) }
    /** How many are still to come. */
    fun later(s: Save, who: Neighbour) = all.count { it.who == who && !ready(s, it) }
    /** Is there something not told yet? */
    fun fresh(s: Save, who: Neighbour) = open(s, who).any { it.id !in s.heard }
}
