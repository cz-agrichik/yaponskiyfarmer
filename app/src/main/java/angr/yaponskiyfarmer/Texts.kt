package angr.yaponskiyfarmer

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Farm.Hint
import angr.yaponskiyfarmer.core.game.Look
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Tutorial.Step
import angr.yaponskiyfarmer.core.learn.Kiriji
import angr.yaponskiyfarmer.core.learn.Kiriji.Note
import angr.yaponskiyfarmer.core.write.Grade
import angr.yaponskiyfarmer.core.write.Remark
import angr.yaponskiyfarmer.core.write.Verdict

/** All the words the player reads. */
object Texts {
    // «котодама» is the name of the learning currency; to rename it — change it here
    fun koto(n: Int) = "$n ${plural(n, "лепесток", "лепестка", "лепестков")}"
    const val kotoAbout = "Лепестки — это котодама, «душа слов». Их дают за верные ответы."

    fun hint(h: Hint) = when (h) {
        Hint.HARVEST -> "Рис созрел! Проведите пальцем по полям — соберём урожай."
        Hint.SOW -> "Есть свободная вода. Нажмите на поле — посадим рис."
        Hint.SELL -> "Рис собран. Продадим его, а на монеты купим новое поле."
        Hint.OPEN -> "Хватает на новое поле! Нажмите на любую лужайку."
        Hint.KANA_FIRST -> "Начнём с азбуки? Научу писать первые буквы. За каждую дают лепестки."
        Hint.KANA -> "Рис растёт. Самое время для азбуки: ряд букв — и чай."
        Hint.LEARN_FIRST -> "Хирагана готова! Теперь слова. За них тоже дают лепестки."
        Hint.LEARN -> "Рис растёт. Самое время поучить слова."
        Hint.WAIT -> "Можно вызвать дождь: рис созреет быстрее. Или почитать рассказ."
    }

    const val learn = "Слова"
    const val alphabet = "Азбука"
    const val sell = "Продать"
    const val rain = "Дождь"
    const val newPlot = "Новое поле!"
    const val buyTitle = "Открыть новое поле?"
    const val buyNote = "Лепестками за слова или монетами за рис — как удобнее."
    const val notNow = "Не сейчас"
    fun ripeIn(ms: Long): String { val s = (ms + 999) / 1000; return "ещё ${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

    const val newWord = "Новое слово"
    const val whatMeans = "Что это значит?"
    const val howSay = "Как это по-японски?"
    const val buildIt = "Соберите слово"
    const val next = "Дальше"
    const val gotIt = "Запомнили"
    val right = listOf("Верно!", "Отлично!", "Так держать!", "Молодцы!")
    fun wrong(kiriji: String, ru: String) = "$kiriji — $ru"
    const val comesBack = "Ничего страшного, слово ещё вернётся."
    const val roundOver = "Раунд пройден!"
    fun met(n: Int) = "Новых слов: $n"
    const val again = "Ещё раунд"
    const val toFarm = "На ферму"

    fun note(n: Note) = when (n) {
        Note.LONG -> "Двоеточие — звук тянется вдвое дольше."
        Note.DOUBLE -> "Две согласные подряд — короткая задержка перед звуком."
        Note.SI -> "«Си», «ся» звучат мягко, ближе к «щи», «ща»."
        Note.TI -> "«Ти», «тя» звучат ближе к «чи», «чя»."
        Note.DZ -> "«Дз» — один слитный звонкий звук."
        Note.HU -> "«Фу» — лёгкий выдох, между «ф» и «х»."
    }

    // ---------------------------------------------------------------- the beginning

    class IntroPage(val title: String, val text: String)
    val intro = listOf(
        IntroPage("Переезд", "Город остался позади. Папа ведёт маленький грузовик, дочка шуршит печеньем, вещи подпрыгивают на кочках. За окном горы, река и ни одного светофора."),
        IntroPage("Бабушкин дом", "Дом старый, но крепкий, и бабушка уже ставит чайник. Вокруг когда-то росло рисовое поле. Теперь там трава и цветы, а папа рис видел только в тарелке."),
        IntroPage("Душа слов", "«Начнём со слов, — говорит бабушка. — У каждого слова есть душа, котодама. Назовёшь вещь по-японски правильно, и она тебе поможет». Учите слова, и ферма оживёт."),
    )
    const val introNext = "Дальше"
    const val introLesson = "Начать с бабушкой"
    const val introAlone = "Осмотрюсь сам"

    // ---------------------------------------------------------------- the lesson

    fun stepTitle(s: Step) = when (s) {
        Step.SOW -> "Посадите рис"
        Step.KANA -> "Первые две буквы"
        Step.LEARN -> "Первые два слова"
        Step.RAIN -> "Вызовите дождь"
        Step.HARVEST -> "Соберите урожай"
        Step.SELL -> "Продайте рис"
        Step.OPEN -> "Откройте новое поле"
        Step.BOOKS -> "На потом: рассказы"
        Step.HELP -> "Загляните в Рисопедию"
        Step.GOAL -> "Дальше — сами"
    }
    fun stepText(s: Step) = when (s) {
        Step.SOW -> "Нажмите на поле с водой. А лучше ведите пальцем сразу по всем."
        Step.KANA -> "Рису нужно ${Balance.GROW_MS / 60_000} минуты, стоять над ним незачем. Пойдёмте, покажу, как пишутся あ и い. Прямо пальцем."
        Step.LEARN -> "Буквы учат по рядам, слова — рядом с ними. Возьмём два самых нужных: рис и вода."
        Step.RAIN -> "Вот и лепестки: столько раз вы вспомнили верно. Отдайте ${Balance.RAIN_KOTO} за дождь. Первый дождь щедрый, рис созреет сразу."
        Step.HARVEST -> "Золотой — значит, готов. Проведите по нему пальцем."
        Step.SELL -> "Себе оставим горсточку, остальное в город. Кнопка с монетой."
        Step.OPEN -> "Нажмите на лужайку рядом с водой. Платить можно лепестками или монетами."
        Step.BOOKS -> "Когда наберётся несколько десятков слов, загляните сюда: рассказы про нашу семью. Любое слово можно нажать и узнать."
        Step.HELP -> "Тут всё, что я знаю: про рис, про слова, про экзамен, азбуки и грамматику. Просто откройте и полистайте."
        Step.GOAL -> "Откройте все поля и выучите слова начального уровня. Здесь видно, сколько их уже знакомо. Не спешите: рис не любит спешки."
    }
    /** What is going on with the step right now; null — nothing to add. */
    fun stepLive(step: Step, s: Save, now: Long): String? {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.SOW -> "Посажено ${looks.count { it == Look.GROWING || it == Look.RIPE }} из ${s.plots.count { it.open }}"
            Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) "Лепестков ${s.koto} из ${Balance.RAIN_KOTO}: ещё один раунд" else null
            Step.HARVEST -> looks.count { it == Look.RIPE }.let { if (it > 0) "Осталось собрать: $it" else null }
            Step.OPEN -> "Новое поле: ${koto(Balance.plotKoto(s.bought))}, у вас ${s.koto}"
            else -> null
        }
    }
    const val understood = "Понятно"
    const val skipLesson = "Пропустить"

    // ---------------------------------------------------------------- the alphabet

    fun signsKnown(n: Int, all: Int) = "Знакомо $n из $all основных знаков"
    fun kanaButton(row: List<String>, due: Int) = when {
        row.isNotEmpty() && due > 0 -> "Урок: ${row.joinToString(" ")}  и повторить $due"
        row.isNotEmpty() -> "Урок: ${row.joinToString(" ")}"
        due > 0 -> "Повторить: $due"
        else -> "Повторить досрочно"
    }
    const val voiced = "Со значками ゛ и ゜"
    const val small = "С маленькими や ゆ よ"
    const val voicedAbout = "Знакомый знак со значком. Две чёрточки делают звук звонким, кружок превращает «х» в «п»."
    fun pair(t: String) = "${t.dropLast(1)} и маленькая ${t.takeLast(1)} читаются одним слогом."
    const val notMet = "Ещё не встречали"
    val ways = listOf("Как пишется", "По образцу", "По памяти")
    const val newSign = "Новая буква"
    const val tryIt = "Попробую написать"
    fun trace(ask: String) = "Обведите: «$ask»"
    fun strokeOf(i: Int, n: Int) = "Черта $i из $n: ведите от розовой точки"
    const val traced = "Получилось!"
    const val write = "Напишите по памяти"
    const val howRead = "Как это читается?"
    const val whichSign = "Какая это буква?"
    const val undo = "Стереть черту"
    const val check = "Проверить"
    const val forgot = "Не помню"
    const val lookAgain = "Посмотрите ещё раз, она вернётся."
    const val onceMore = "Ещё раз"
    const val nowYouKnow = "Теперь вы знаете"
    const val canRead = "И уже можете прочитать"

    fun grade(v: Verdict) = when (v.grade) {
        Grade.FINE -> if (v.percent >= 95) "Как в прописях! ${v.percent}%" else "Верно! ${v.percent}%"
        Grade.FAIR -> "Засчитано, ${v.percent}%. Но есть замечание:"
        Grade.WRONG -> "Пока не то."
    }
    private val nth = listOf("Первая", "Вторая", "Третья", "Четвёртая", "Пятая", "Шестая", "Седьмая")
    private fun stroke(i: Int) = "${nth.getOrElse(i) { "${i + 1}-я" }} черта"
    fun remark(r: Remark) = when (r) {
        is Remark.Count -> "Черт должно быть ${r.need}, а у вас ${r.got}."
        is Remark.Missing -> "${stroke(r.stroke)} пропущена."
        Remark.Order -> "Черты пишут в другом порядке."
        is Remark.Backwards -> "${stroke(r.stroke)} идёт в другую сторону."
        is Remark.Crooked -> "${stroke(r.stroke)} не на месте или другой формы."
        is Remark.LooksLike -> "Это больше похоже на ${r.sign} (${Kiriji.of("${r.sign}")})."
        Remark.Unlike -> "Сравните с зелёным образцом."
    }
    fun traceRemark(r: Remark) = if (r is Remark.Backwards) "Верно, но в другую сторону" else "Не совсем: ведите от розовой точки"

    // ---------------------------------------------------------------- the reader

    const val books = "Рассказы"
    const val booksAbout = "Про ту же семью, словами N5. Нажмите на слово, чтобы узнать, что оно значит."
    fun knownPart(part: Float) = "Знакомых слов: ${(part * 100).toInt()}%"
    const val readDone = "прочитано"
    const val sentence = "Перевод предложения"
    const val hide = "Скрыть перевод"
    const val remember = "Запомнить"
    const val willCome = "Придёт в карточках"
    fun level(l: Int) = "Знакомо, уровень $l"
    const val tapWord = "Нажмите на любое слово"
    const val questions = "Проверьте себя"
    fun storyResult(right: Int, all: Int, gain: Int) = "Верно $right из $all" + if (gain > 0) ". +${koto(gain)}" else ""
    const val grammar = "Подробнее"

    const val search = "Поиск: слово, знак, правило"
    const val nothing = "Ничего не нашлось. Попробуйте короче."
    const val contents = "Оглавление"

    const val words = "Слова N5"
    const val deckOff = "выключена"
    fun known(n: Int, all: Int) = "Знакомо $n из $all"
    const val noVoice = "Чтобы слова звучали, добавьте японский язык в настройках телефона: «Синтез речи»."

    private fun plural(n: Int, one: String, few: String, many: String): String {
        val a = n % 100; val b = n % 10
        return if (a in 11..14) many else if (b == 1) one else if (b in 2..4) few else many
    }
}
