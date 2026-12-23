package angr.yaponskiyfarmer.core.help

import angr.yaponskiyfarmer.core.game.Crop

/** What the crops are called, for the app's texts and for the help: «рис», «горсть риса», «50 риса», what it grows on. */
enum class Name(val crop: Crop, val what: String, val of: String, val many: String, val bed: String) {
    RICE(Crop.RICE, "рис", "риса", "риса", "Рисовое поле"),
    DAIKON(Crop.DAIKON, "дайкон", "дайкона", "дайконов", "Грядка дайкона"),
    STRAWBERRY(Crop.STRAWBERRY, "клубника", "клубники", "ягод клубники", "Грядка клубники");

    companion object { fun of(c: Crop) = entries.first { it.crop == c } }
}
val Crop.ru: Name get() = Name.of(this)
