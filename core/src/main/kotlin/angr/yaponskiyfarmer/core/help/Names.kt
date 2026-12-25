package angr.yaponskiyfarmer.core.help

import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Seed

/** What the crops are called, for the app's texts and for the help: «рис», «горсть риса», «50 риса», what it grows on. */
enum class Name(val crop: Crop, val what: String, val of: String, val many: String, val bed: String) {
    RICE(Crop.RICE, "рис", "риса", "риса", "Рисовое поле"),
    DAIKON(Crop.DAIKON, "дайкон", "дайкона", "дайконов", "Грядка дайкона"),
    STRAWBERRY(Crop.STRAWBERRY, "клубника", "клубники", "ягод клубники", "Грядка клубники"),
    SOY(Crop.SOY, "соя", "сои", "стручков сои", "Грядка сои"),
    WASABI(Crop.WASABI, "васаби", "васаби", "корней васаби", "Васаби в ручье"),
    WATERMELON(Crop.WATERMELON, "арбуз", "арбузов", "арбузов", "Бахча с арбузами"),
    TEA(Crop.TEA, "чай", "чая", "корзин чая", "Чайные кусты");

    companion object { fun of(c: Crop) = entries.first { it.crop == c } }
}
val Crop.ru: Name get() = Name.of(this)
/** The fine sorts have names of their own, and they are real ones. */
val Seed.ru: String get() = if (!fine) crop.ru.what else when (crop) {
    Crop.RICE -> "рис «Косихикари»"
    Crop.DAIKON -> "дайкон «Сакурадзима»"
    Crop.STRAWBERRY -> "клубника «Амао»"
    else -> crop.ru.what
}
