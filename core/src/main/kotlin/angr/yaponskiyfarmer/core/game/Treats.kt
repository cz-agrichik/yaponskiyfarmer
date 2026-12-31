package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.JaWord

/** What the family gets on the way to a new crop: a mission waits for it, and only petals buy it — nobody gets further without learning. The names are used in village/treats.txt and in the save. */
enum class Treat { TATAMI, UNIFORM, WORKWEAR, KIMONO;
    val koto: Int get() = Balance.TREAT_KOTO.getValue(this)
}

/** One of the three to choose from; they cost the same and differ in looks only. [name] and [about] — in Russian. */
class Style(val id: String, val of: Treat, val ja: JaWord, val name: String, val about: String)

object Treats {
    /** [title] — what it is, [short] — what one saves for, in the accusative; [why] — grandma asks for it, [thanks] — and is glad of it. */
    class Page(val title: String, val short: String, val why: String, val thanks: String, val styles: List<Style>)

    private val pages: Map<Treat, Page> by lazy {
        Data.sections("village/treats.txt").entries.associate { (head, lines) ->
            val (key, title, short) = head.split(';').map { it.trim() }
            val t = Treat.valueOf(key)
            fun said(mark: String) = lines.single { it.startsWith(mark) }.drop(mark.length)
            t to Page(title, short, said("? "), said("! "), lines.filter { it[0] !in "?!" }.map { l -> val (id, ja, name, about) = l.split(';', limit = 4); Style(id, t, Ja.word(ja), name, about) })
        }
    }
    fun page(t: Treat) = pages.getValue(t)
    val styles: List<Style> get() = Treat.entries.flatMap { page(it).styles }

    /** What has to be bought for the mission that goes on now — or was missed by an old save. */
    fun due(s: Save): List<Treat> = Missions.all.take(s.missions + 1).mapNotNull { it.treat }.filter { it !in s.treats }
    fun chosen(s: Save, t: Treat): Style? = s.treats[t]?.let { id -> page(t).styles.firstOrNull { it.id == id } }
    fun buy(s: Save, x: Style): Save? = if (x.of !in due(s) || s.koto < x.of.koto) null else s.copy(koto = s.koto - x.of.koto, treats = s.treats + (x.of to x.id))
}
