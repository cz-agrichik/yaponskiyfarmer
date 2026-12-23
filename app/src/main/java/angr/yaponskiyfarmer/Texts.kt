package angr.yaponskiyfarmer

import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Customer
import angr.yaponskiyfarmer.core.game.Farm.Hint
import angr.yaponskiyfarmer.core.game.Look
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Mission
import angr.yaponskiyfarmer.core.game.Missions
import angr.yaponskiyfarmer.core.game.Orders
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Tutorial.Step
import angr.yaponskiyfarmer.core.help.Help
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.Alphabet
import angr.yaponskiyfarmer.core.learn.Glyph
import angr.yaponskiyfarmer.core.learn.Glyphs
import angr.yaponskiyfarmer.core.learn.Kana
import angr.yaponskiyfarmer.core.learn.KanaKind
import angr.yaponskiyfarmer.core.learn.Kiriji
import angr.yaponskiyfarmer.core.learn.Kiriji.Note
import angr.yaponskiyfarmer.core.learn.Pace
import angr.yaponskiyfarmer.core.learn.Strand
import angr.yaponskiyfarmer.core.learn.Task
import angr.yaponskiyfarmer.core.read.Stories
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Need
import angr.yaponskiyfarmer.core.school.Teacher
import angr.yaponskiyfarmer.core.write.Remark

/** All the words the player reads. */
object Texts {
    // «котодама» is the name of the learning currency; to rename it — change it here
    fun koto(n: Int) = "$n ${plural(n, "лепесток", "лепестка", "лепестков")}"
    const val kotoAbout = "Лепестки — это котодама, «душа слов». Их дают за верные ответы."

    fun hint(h: Hint, t: Task) = when (h) {
        Hint.HARVEST -> "Созрело! Проведите пальцем по полям — соберём урожай."
        Hint.MISSION -> "Миссия выполнена! Нажмите на полоску вверху, там награда."
        Hint.ORDER -> "На заказ уже хватает. Загляните на доску, папа отвезёт."
        Hint.SOW -> "Есть пустые поля. Проведите по ним пальцем — засеем."
        Hint.BUILD -> "Земля стоит без дела. Нажмите на лужайку с колышками и постройте поле."
        Hint.OPEN -> "Хватает на новый участок! Нажмите на любой заросший."
        Hint.STUDY -> when (t) {
            is Task.Talk -> "В школе новый урок: «${t.lesson.title}». Всё растёт, самое время сходить."
            is Task.Signs -> if (t.row.isNotEmpty()) "Всё растёт. Самое время для азбуки: ряд букв — и чай." else "Буквы пора повторить, пока не забылись."
            is Task.Words -> if (t.due > 0) "Слова соскучились: пора повторить." else "Всё растёт. Самое время поучить слова."
            is Task.Kanji -> if (t.row.isNotEmpty()) "Всё растёт. Самое время для кандзи: пара знаков, и можно чай." else "Кандзи пора повторить, пока помнятся."
            is Task.Early -> "Лепестков маловато. Повторим знакомое?"
            Task.Rest -> "Всё, что вы выбрали учить, пройдено! В школе можно добавить темы."
        }
        Hint.WAIT -> "Можно вызвать дождь: созреет быстрее. Или заглянуть в библиотеку."
    }

    const val alphabet = "Азбука"

    // ---------------------------------------------------------------- the school and the course

    const val study = "Учить"
    const val school = "Школа"
    const val lesson = "Урок"
    /** What the course offers: on the button «Учить» and after every round. */
    fun task(t: Task) = when (t) {
        is Task.Talk -> "Урок: ${t.lesson.title}"
        is Task.Signs -> if (t.row.isEmpty()) "Повторить буквы: ${t.due}" else "Буквы: ${t.row.joinToString(" ") { it.text }}"
        is Task.Words -> if (t.fresh) "Новые слова" else "Повторить слова: ${t.due}"
        is Task.Kanji -> if (t.row.isEmpty()) "Повторить кандзи: ${t.due}" else "Кандзи: ${t.row.joinToString(" ") { it.text }}"
        is Task.Early -> when (t.strand) { Strand.WORDS -> "Знакомые слова"; Strand.KANJI -> "Знакомые кандзи"; else -> "Знакомые буквы" }
        Task.Rest -> "Всё выбранное пройдено"
    }

    const val plan = "Что учим"
    const val planAbout = "Кнопка «Учить» на ферме берёт задания из этих тем вперемешку: чаще то, чего накопилось больше и что вы отметили."
    const val planLast = "Хотя бы одну тему нужно оставить."
    const val planAll = "Всё"
    const val planLetters = "Буквы"
    const val planWords = "Слова"
    const val planKanji = "Кандзи"
    const val planLessons = "Уроки"
    fun subject(k: Strand) = when (k) { Strand.IDEAS -> "Уроки о языке и обычаях"; Strand.GRAMMAR -> "Уроки грамматики"; else -> strand(k) }
    fun pace(p: Pace) = when (p) { Pace.OFF -> "Не учить"; Pace.NORMAL -> "Обычно"; Pace.MORE -> "Чаще" }
    const val notStudied = "сейчас не учим"
    /** Why there is nothing to study in a subject now. */
    fun waits(k: Strand, s: Save): String {
        val a = when (k) { Strand.HIRAGANA -> Alphabet.HIRAGANA; Strand.KATAKANA -> Alphabet.KATAKANA; else -> null }
        val gate = if (k == Strand.KANJI) Glyphs.waits(s) else a?.let { Kana.waits(it, s) }
        val next = if (a == null && k != Strand.KANJI) Lessons.all.firstOrNull { it.strand == k && it.id !in s.lessons } else null
        return when { gate != null -> lessonFirst(Lessons.byId.getValue(gate)); next != null -> needs(next, s); else -> "Всё пройдено" }
    }
    fun booksRead(n: Int, all: Int) = "Прочитано $n из $all"

    // ---------------------------------------------------------------- the settings

    const val settings = "Настройки"
    const val you = "Вы"
    const val yourName = "Как вас зовут?"
    /** «, Аня-сан» — to put after the first word; empty — we don't know the name. */
    fun san(s: Save) = s.name.trim().let { if (it.isEmpty()) "" else ", $it-сан" }
    fun nameAbout(s: Save) = if (s.name.isBlank()) "По имени к вам будут обращаться в деревне. Можно и не говорить." else "В деревне вас будут звать ${s.name.trim()}-сан."
    const val language = "Язык"
    const val languageAbout = "На нём с вами говорит игра. Пока он один, другие появятся здесь же."
    const val account = "Аккаунт"
    const val noAccount = "Вы играете без аккаунта. Всё хранится только на этом телефоне: удалите игру — пропадёт и ферма, и японский."
    const val signIn = "Войти"
    const val accountSoon = "Вход ещё не готов. С ним прогресс можно будет перенести на другой телефон."
    fun version(v: String) = "Версия $v"
    const val sources = "Источники и лицензии"

    const val restart = "Начать заново"
    fun restartTitle(all: Boolean) = if (all) "Стереть всё" else "Новая ферма"
    fun restartGone(all: Boolean) = if (all) "Пропадёт и ферма, и японский: слова, буквы, кандзи, уроки, прочитанные рассказы и выбор тем. Всё как при первом запуске." else "Ферма начнётся с четырёх полей и переезда: монеты, лепестки, земля, урожай и миссии пропадут."
    fun restartStays(all: Boolean, s: Save) = if (all) "Останутся только имя и язык." else "Японский останется: слов ${s.words.size}, букв ${s.signs.size}, кандзи ${s.kanji.size}, уроков ${s.lessons.size}, рассказов ${s.read.size}, и то, что вы выбрали учить."
    fun restartSure(all: Boolean) = if (all) "Точно стереть всё? Вернуть будет нельзя." else "Точно начать новую ферму? Старую вернуть будет нельзя."
    const val yes = "Да, заново"
    const val no = "Нет"

    fun teacher(t: Teacher) = when (t) { Teacher.DEER -> "Сика-сэнсэй"; Teacher.MACAQUE -> "Сару-сэнсэй" }
    const val lessonOver = "Урок окончен"
    const val wordsCome = "Эти слова придут в карточках"
    const val readMore = "Подробнее в ${Help.IN}"
    fun lessonFirst(l: Lesson) = "Сначала урок «${l.title}»"
    /** What is missing before the lesson. */
    fun needs(l: Lesson, s: Save) = "Сначала: " + l.needs.filter { !it.met(s) }.joinToString(", ") { n ->
        when (n) {
            is Need.Lesson -> "урок «${Lessons.byId.getValue(n.id).title}»"
            is Need.Signs -> (n.n - n.have(s)).let { "ещё $it ${plural(it, "буква", "буквы", "букв")}" }
            is Need.Words -> (n.n - s.words.size).let { "ещё $it ${plural(it, "слово", "слова", "слов")}" }
            is Need.Kanji -> "ещё ${n.n - s.kanji.size} кандзи"
        }
    }
    fun percent(x: Float) = if (x > 0 && x < .01f) "<1%" else "${(x * 100).toInt()}%"
    const val wayToN5 = "пути к N5, начальному уровню"
    fun strand(k: Strand) = when (k) { Strand.HIRAGANA -> "Хирагана"; Strand.KATAKANA -> "Катакана"; Strand.WORDS -> "Слова"; Strand.GRAMMAR -> "Грамматика"; Strand.KANJI -> "Кандзи"; Strand.IDEAS -> "Понятия" }
    fun strandSign(k: Strand) = when (k) { Strand.HIRAGANA -> "あ"; Strand.KATAKANA -> "ア"; Strand.WORDS -> "語"; Strand.GRAMMAR -> "文"; Strand.KANJI -> "漢"; Strand.IDEAS -> "心" }
    fun glyphs(l: List<Glyph>) = "Кандзи: от ${l.first().text} до ${l.last().text}"
    const val road = "Дорога"
    const val roadAbout = "Уроки, буквы и кандзи по порядку. Слова идут рядом всю дорогу и открывают новые уроки."
    const val youAreHere = "Вы здесь"
    fun signs(a: Alphabet, k: KanaKind?) = (if (a == Alphabet.HIRAGANA) "Хирагана" else "Катакана") + when (k) { KanaKind.PLAIN -> ": основные знаки"; KanaKind.VOICED -> ": со значками ゛ и ゜"; KanaKind.SMALL -> ": с маленькими や ゆ よ"; null -> ": все знаки" }
    fun taken(n: Int, all: Int) = "Пройдено $n из $all"
    const val grammarAbout = "Вся грамматика N5. Нажмите на правило, чтобы прочитать о нём. Уроки есть пока не ко всем."
    const val lessonLater = "урок впереди"
    const val onlyArticle = "статья"

    // ---------------------------------------------------------------- the farm

    const val newLand = "Наша земля!"
    const val landTitle = "Купить этот участок?"
    const val landNote = "Земля останется вашей насовсем. Что на ней построить, решите потом."
    const val notNow = "Не сейчас"
    const val close = "Закрыть"
    fun clock(ms: Long): String { val s = (ms + 999) / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

    const val buildTitle = "Что построим?"
    const val buildNote = "Участок ваш. Передумаете — поле можно продать, земля останется."
    fun cropNote(c: Crop) = "растёт ${c.growMs / 60_000} мин, даёт ${c.harvest}"
    fun opensAfter(x: Mission) = "откроет миссия: ${x.amount} ${x.crop.ru.many}"
    fun ripeIn(ms: Long) = if (ms > 0) "Созреет через ${clock(ms)}" else "Уже созрело!"
    const val sellBed = "Продать"
    const val sellNote = "Вернётся половина цены, посадки пропадут. Земля останется вашей."
    const val lastBed = "Это последнее поле, его не продать: ферма не может совсем без посадок."

    // ---------------------------------------------------------------- the orders and the missions

    const val orders = "Заказы"
    const val barn = "В амбаре"
    const val deliver = "Отвезти"
    const val another = "Другой"
    fun orderIn(ms: Long) = "Новый заказ через ${clock(ms)}"
    /** Who asks, and why. */
    fun customer(c: Customer): Pair<String, String> = when (c) {
        Customer.ONIGIRI -> "Лавка онигири" to "К обеду выстроится очередь."
        Customer.SCHOOL -> "Школа" to "Сегодня дежурит третий класс, повар волнуется."
        Customer.NEIGHBOUR -> "Соседка Танака" to "Внуки приехали. Все пятеро."
        Customer.INN -> "Гостиница у источника" to "Гости выходят из воды голодные."
        Customer.STATION -> "Буфет на станции" to "Поезд стоит четыре минуты, надо успеть."
        Customer.TEMPLE -> "Храм на холме" to "Готовят угощение к празднику."
        Customer.TEAHOUSE -> "Чайная" to "К чаю нужно что-то ещё, кроме чая."
        Customer.SHOP -> "Деревенский магазин" to "Полка пустая, кот на ней спит."
    }
    const val mission = "Миссия"
    fun missionTitle(x: Mission) = "Вырастить ${x.amount} ${x.crop.ru.many}"
    fun missionText(x: Mission) = when (x.crop) {
        Crop.RICE -> "Семья ест рис каждый день, да и соседи просят. Считается всё, что собрано с полей: продавать можно смело."
        Crop.DAIKON -> "Дайкон хрустит, солится и варится. Бабушка знает двадцать блюд и хочет проверить, все ли помнит."
        Crop.STRAWBERRY -> "Дочка обещала подруге в Токио целую коробку. Правда, половину ягод она съедает на грядке."
    }
    fun missionCount(done: Int, all: Int) = "Собрано $done из $all"
    fun opens(c: Crop) = "и новое растение: ${c.ru.what}"
    const val reward = "Награда"
    const val take = "Забрать"
    const val missionsOver = "Все миссии выполнены"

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
        Step.SCHOOL -> "Сходите в школу"
        Step.KANA -> "Первые две буквы"
        Step.RAIN -> "Вызовите дождь"
        Step.HARVEST -> "Соберите урожай"
        Step.ORDER -> "Отвезите заказ"
        Step.LAND -> "Купите землю"
        Step.BUILD -> "Постройте рисовое поле"
        Step.MISSION -> "Первая миссия"
        Step.PLAN -> "Школа всегда под рукой"
        Step.HELP -> "Загляните в ${Help.TO}"
        Step.GOAL -> "Дальше — сами"
    }
    fun stepText(s: Step) = when (s) {
        Step.SOW -> "Нажмите на поле с водой. А лучше ведите пальцем сразу по всем."
        Step.SCHOOL -> "Рису нужно ${Crop.RICE.growMs / 60_000} минуты, стоять над ним незачем. Через дорогу школа, там уже ждёт Сика-сэнсэй: два коротких урока, и можно браться за буквы."
        Step.KANA -> "Теперь сами буквы. Покажу, как пишутся あ и い. Прямо пальцем."
        Step.RAIN -> "Вот и лепестки: столько раз вы вспомнили верно. Отдайте ${Balance.RAIN_KOTO} за дождь. Первый дождь щедрый, рис созреет сразу."
        Step.HARVEST -> "Золотой — значит, готов. Проведите по нему пальцем."
        Step.ORDER -> "Лавке онигири нужно ровно столько, сколько мы собрали. Откройте доску и жмите «Отвезти»: папа уже греет мотор."
        Step.LAND -> "Нажмите на заросший участок рядом с полем. Земля покупается один раз и насовсем. Хватит и лепестков."
        Step.BUILD -> "Теперь на ней можно строить. Нажмите на лужайку с колышками и выберите рисовое поле, оно стоит ${Crop.RICE.bed} монет."
        Step.MISSION -> "Слева вверху — наше большое дело: вырастить ${Missions.all[0].amount} риса. Считается всё, что собрали, даже если уже увезли. Справимся — посадим что-нибудь новое."
        Step.PLAN -> "Кнопка «Учить» сама знает, что вам сейчас нужнее. А тут, в школе, видно весь путь. Там же можно выбрать, что учить. А почитать для себя — это в библиотеку, к толстому коту."
        Step.HELP -> "Дочка записала сюда всё важное: как играть, буквы, грамматику, экзамен. Есть поиск. Просто откройте и полистайте."
        Step.GOAL -> "Обживите всю землю вокруг дома и выучите слова начального уровня. Не спешите: рис не любит спешки."
    }
    /** What is going on with the step right now; null — nothing to add. */
    fun stepLive(step: Step, s: Save, now: Long): String? {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.SOW -> "Посажено ${looks.count { it == Look.GROWING || it == Look.RIPE }} из ${s.plots.count { it.bed != null }}"
            Step.SCHOOL -> "Уроков пройдено ${s.lessons.size.coerceAtMost(2)} из 2"
            Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) "Лепестков ${s.koto} из ${Balance.RAIN_KOTO}: ещё один раунд" else null
            Step.HARVEST -> looks.count { it == Look.RIPE }.let { if (it > 0) "Осталось собрать: $it" else null }
            Step.ORDER -> s.orders.firstOrNull()?.let { o -> if (Orders.ready(s, o, now)) null else "Нужно " + o.goods.entries.joinToString { (c, n) -> "${c.ru.of} $n, в амбаре ${s.has(c)}" } }
            Step.LAND -> "Участок стоит ${koto(Balance.landKoto(s.bought))}, у вас ${s.koto}"
            Step.BUILD -> if (s.coins < Crop.RICE.bed) "Монет ${s.coins} из ${Crop.RICE.bed}: отвезите ещё заказ" else null
            else -> null
        }
    }
    const val understood = "Понятно"
    const val skipLesson = "Пропустить"

    // ---------------------------------------------------------------- the alphabet

    fun signsKnown(n: Int, all: Int) = "Знакомо $n из $all основных знаков"
    fun kanaButton(row: List<String>, due: Int) = when {
        row.isNotEmpty() && due > 0 -> "Ряд: ${row.joinToString(" ")}  и повторить $due"
        row.isNotEmpty() -> "Ряд: ${row.joinToString(" ")}"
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
    const val newGlyph = "Новый кандзи"
    const val whichGlyph = "Какой это знак?"
    const val howWritten = "Как это пишут?"
    const val kun = "кун"
    const val on = "он"
    const val tryIt = "Попробую написать"
    fun trace(ask: String) = "Обведите: «$ask»"
    fun strokeOf(i: Int, n: Int, shown: Boolean) = "Черта $i из $n" + if (shown) ": ведите от розовой точки" else ""
    const val traced = "Получилось!"
    const val write = "Напишите по памяти"
    const val howRead = "Как это читается?"
    const val whichSign = "Какая это буква?"
    const val forgot = "Не помню"
    const val onceMore = "Ещё раз"
    const val nowYouKnow = "Теперь вы знаете"
    const val canRead = "И уже можете прочитать"

    fun end(e: End) = when (e) {
        End.FINE -> "Как в прописях!"
        End.FAIR -> "Верно, хоть и не с первого раза."
        End.WRONG -> "Одну черту пришлось показать. Знак ещё вернётся."
        End.FORGOT -> "Посмотрите ещё раз, она вернётся."
    }
    /** Why the stroke just drawn is gone. */
    fun remark(r: Remark) = when (r) {
        Remark.ORDER -> "Сейчас очередь другой черты."
        Remark.BACKWARDS -> "Черта та, но ведут её в другую сторону."
        Remark.JOINED -> "Здесь две черты: оторвите палец."
        Remark.SHORT -> "Доведите черту до конца."
        Remark.WRONG -> "Черта другой формы или не на месте."
    }
    const val shown = "Ведите от розовой точки."

    // ---------------------------------------------------------------- the reader

    const val library = "Библиотека"
    const val catName = "Нэко-сан"
    const val catAdvises = "Нэко-сан советует"
    /** What the cat says: first about the books, then — each time he is stroked. */
    fun cat(s: Save): List<String> {
        val next = Stories.next(s.read)
        return listOf(
            when {
                next == null -> "Всё прочитали${san(s)}? Берите по второму разу. Я на одной книге сплю третий год."
                s.read.isEmpty() -> "Проходите${san(s)}. Тут читают для себя. Начните с «${next.titleRu}»."
                else -> "А, это вы${san(s)}. Держите «${next.titleRu}». Тёплая, я на ней спал."
            },
            "Незнакомое слово? Нажмите на него. Вставать за словарём я не буду.",
            "Я не толстый. Я начитанный.",
            "Не понимаете половину? Обычное дело. Читайте вторую.",
            "Мр-р. Чуть левее. Теперь можно и почитать.",
            "Читать лучше лёжа. Я проверял.",
        )
    }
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
