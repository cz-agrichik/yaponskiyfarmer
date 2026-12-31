package angr.yaponskiyfarmer.core.game

/** A mission: grow [amount] of [crop] in all — sold or not — and get the family a [treat], if there is one. What it gives is a new crop to sow, and nothing else: that is reward enough. */
class Mission(val crop: Crop, val amount: Int, val opens: Crop, val treat: Treat? = null)

/** The missions go one after another; Save.missions — how many are over. A new crop: Crop, a mission that opens it, pictures in Art, texts. */
object Missions {
    val all = listOf(
        Mission(Crop.RICE, 50, Crop.DAIKON),
        Mission(Crop.DAIKON, 80, Crop.STRAWBERRY, Treat.TATAMI),
        Mission(Crop.STRAWBERRY, 150, Crop.SOY, Treat.UNIFORM),
        Mission(Crop.SOY, 250, Crop.WASABI, Treat.WORKWEAR),
        Mission(Crop.WASABI, 120, Crop.WATERMELON, Treat.KIMONO),
        Mission(Crop.WATERMELON, 130, Crop.TEA),
    )

    /** null — all are over for now. */
    fun now(s: Save): Mission? = all.getOrNull(s.missions)
    fun grown(s: Save): Int = now(s)?.let { (s.grown[it.crop] ?: 0).coerceAtMost(it.amount) } ?: 0
    /** Enough is grown… */
    fun full(s: Save): Boolean = now(s)?.let { grown(s) >= it.amount } ?: false
    /** …and everything is bought. */
    fun done(s: Save): Boolean = full(s) && Treats.due(s).isEmpty()
    fun take(s: Save): Save? = if (done(s)) s.copy(missions = s.missions + 1) else null
}
