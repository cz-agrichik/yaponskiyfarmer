package angr.yaponskiyfarmer.core.game

/** A mission: grow [amount] of [crop] in all — sold or not. For it — [coins] and a new crop to build beds for. */
class Mission(val crop: Crop, val amount: Int, val coins: Int, val opens: Crop?)

/** The missions go one after another; Save.missions — how many are over. A new crop: Crop, a mission that opens it, pictures in Art, texts. */
object Missions {
    val all = listOf(
        Mission(Crop.RICE, 50, 60, Crop.DAIKON),
        Mission(Crop.DAIKON, 40, 120, Crop.STRAWBERRY),
        Mission(Crop.STRAWBERRY, 60, 300, null),
    )

    /** null — all are over for now. */
    fun now(s: Save): Mission? = all.getOrNull(s.missions)
    fun grown(s: Save): Int = now(s)?.let { (s.grown[it.crop] ?: 0).coerceAtMost(it.amount) } ?: 0
    fun done(s: Save): Boolean = now(s)?.let { grown(s) >= it.amount } ?: false
    fun take(s: Save): Save? { val m = now(s); return if (m == null || !done(s)) null else s.copy(missions = s.missions + 1, coins = s.coins + m.coins) }
}
