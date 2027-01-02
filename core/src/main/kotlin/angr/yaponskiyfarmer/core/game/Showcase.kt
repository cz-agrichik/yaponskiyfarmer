package angr.yaponskiyfarmer.core.game

import angr.yaponskiyfarmer.core.learn.Alphabet
import angr.yaponskiyfarmer.core.learn.Glyphs
import angr.yaponskiyfarmer.core.learn.Kana
import angr.yaponskiyfarmer.core.learn.Patterns
import angr.yaponskiyfarmer.core.learn.WordState
import angr.yaponskiyfarmer.core.learn.Words
import angr.yaponskiyfarmer.core.school.Lessons

/**
 * A farm in the middle of the game, for the screenshots in the store (docs/RELEASE.md): a little of everything on it. Only the test panel of the debug
 * build opens it, and it is never written to the disk — the player's own farm waits untouched.
 */
object Showcase {
    private const val OPEN = 24
    private val beds = listOf(Crop.RICE, Crop.STRAWBERRY, Crop.SOY, Crop.DAIKON, Crop.WASABI, Crop.WATERMELON)

    fun save(now: Long): Save {
        val land = (0 until Field.SIZE * Field.SIZE).filter { !Field.isHouse(it) }.sortedBy { it / Field.SIZE + it % Field.SIZE }.take(OPEN).toSet()
        // every column is one crop; three of four squares are ripe, the fourth is halfway
        val plots = List(Field.SIZE * Field.SIZE) { i -> val c = beds[i % Field.SIZE]; Plot(open = i in land, bed = c.takeIf { i in land }, sownAt = if (i !in land) null else if ((i / Field.SIZE + i % Field.SIZE) % 4 == 3) now - c.growMs / 2 else 0) }
        fun known(ids: List<String>) = ids.mapIndexed { i, id -> id to WordState(if (i % 5 == 4) Balance.LEARNT - 1 else Balance.LEARNT, if (i % 5 == 4) 0 else now) }.toMap()
        return Orders.fill(Save(
            plots = plots, name = "Аня", met = true, tutorial = Tutorial.OVER, helpSeen = true, coins = 860, koto = 145, harvests = 90, rains = 30, deliveries = 34, missions = 5, rounds = 40, boughtKoto = 12,
            stock = mapOf(Crop.RICE to 42, Crop.DAIKON to 21, Crop.STRAWBERRY to 28, Crop.SOY to 15, Crop.WASABI to 8, Crop.WATERMELON to 6), grown = mapOf(Crop.WATERMELON to 84),
            orders = listOf(Order(Customer.INN, mapOf(Crop.RICE to 12, Crop.STRAWBERRY to 8, Crop.WASABI to 4), 212), Order(Customer.TEAHOUSE, mapOf(Crop.STRAWBERRY to 16), 74), Order(Customer.SCHOOL, mapOf(Crop.DAIKON to 9, Crop.WATERMELON to 8), 158)),
            asks = mapOf(Neighbour.TANAKA to Ask(mapOf(Crop.DAIKON to 12), 21, 33, koto = 5), Neighbour.KENTA to Ask(mapOf(Crop.WATERMELON to 10), 60, 75, koto = 6), Neighbour.NATSU to Ask(mapOf(Crop.STRAWBERRY to 12), 19, 34, koto = 4)),
            hearts = mapOf(Neighbour.TANAKA to Balance.LEVELS[2] + 140, Neighbour.KENTA to Balance.LEVELS[1] + 210, Neighbour.NATSU to Balance.LEVELS[1] + 90),
            bag = mapOf(Seed(Crop.WATERMELON).key to 6, Seed(Crop.STRAWBERRY, fine = true).key to 3),
            treats = mapOf(Treat.TATAMI to "ryukyu", Treat.UNIFORM to "sailor", Treat.WORKWEAR to "overall", Treat.KIMONO to "komon"),
            lessons = Lessons.all.map { it.id }.take(16).toSet(), read = emptySet(),
            signs = known(Kana.of(Alphabet.HIRAGANA).map { it.text }), words = known(Words.all.take(120).map { it.id }), kanji = known(Glyphs.all.take(14).map { "${it.sign}" }), patterns = known(Patterns.all.take(20).map { it.id }),
        ))
    }
}
