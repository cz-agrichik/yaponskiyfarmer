package angr.yaponskiyfarmer

import angr.yaponskiyfarmer.core.game.Ask
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Customer
import angr.yaponskiyfarmer.core.game.Farm.Hint
import angr.yaponskiyfarmer.core.game.Look
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Mission
import angr.yaponskiyfarmer.core.game.Missions
import angr.yaponskiyfarmer.core.game.Neighbour
import angr.yaponskiyfarmer.core.game.Neighbours
import angr.yaponskiyfarmer.core.game.Orders
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Seed
import angr.yaponskiyfarmer.core.game.Style
import angr.yaponskiyfarmer.core.game.Treat
import angr.yaponskiyfarmer.core.game.Treats
import angr.yaponskiyfarmer.core.game.Trouble
import angr.yaponskiyfarmer.core.game.TroubleKind
import angr.yaponskiyfarmer.core.game.Troubles
import angr.yaponskiyfarmer.core.game.Tutorial.Step
import angr.yaponskiyfarmer.core.help.Help
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.learn.Kiriji.Note
import angr.yaponskiyfarmer.core.read.Stories
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.school.Talk
import angr.yaponskiyfarmer.core.school.Teacher
import angr.yaponskiyfarmer.core.write.Remark
import kotlin.math.roundToInt

/** All the words the player reads. */
object Texts {
    // «котодама» is the name of the learning currency; to rename it — change it here
    /** «Не хватает» so many. */
    private fun short(n: Int) = "$n ${if (n % 10 == 1 && n % 100 != 11) "лепестка" else "лепестков"}"
    fun koto(n: Int) = "$n ${plural(n, "лепесток", "лепестка", "лепестков")}"

    fun hint(h: Hint, t: Task, s: Save) = when (h) {
        Hint.HARVEST -> "Созрело! Проведите пальцем по полям — соберём урожай."
        Hint.MISSION -> "Миссия выполнена! Нажмите на полоску вверху: там новое растение."
        Hint.ORDER -> "Кому-то уже можно отдать. Нажмите на того, над кем восклицательный знак, или на «Заказы»."
        Hint.SOW -> "Земля пустует, а в мешочке есть семена. Нажмите «Семена» и возьмите, какие нравятся."
        Hint.SHOP -> "Земля пустует, и семена кончились. Нажмите «Семена», а там «В лавку»."
        Hint.TREAT -> "Лепестков хватает на ${Treats.page(Treats.due(s).first()).short}! Нажмите на миссию вверху и выбирайте."
        Hint.SAVE -> Treats.due(s).first().let { "Урожая для миссии достаточно. На ${Treats.page(it).short} не хватает ещё ${short(it.koto - s.koto)}: самое время поучиться." }
        Hint.OPEN -> "Хватает на новый участок! Нажмите на любой заросший."
        Hint.STUDY -> when (t) {
            is Task.Talk -> if (t.lesson === Lessons.hello) "Всё растёт. Самое время познакомиться с Сика-сэнсэем." else "В школе новый урок: «${t.lesson.title}». Всё растёт, самое время сходить."
            is Task.Mix -> "Всё растёт. Самое время поучиться — и чай."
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
        is Task.Talk -> if (t.lesson === Lessons.hello) "Знакомство с Сика-сэнсэем" else "Урок: ${t.lesson.title}"
        is Task.Mix -> mix(t)
        Task.Rest -> "Всё выбранное пройдено"
    }

    /** What is in play now: «Учим: い ま す, 2 слова». At the very beginning — what will come. */
    private fun mix(t: Task.Mix): String {
        val play = listOfNotNull(
            t.signs.joinToString(" ").ifEmpty { null },
            t.words.let { if (it > 0) "$it ${plural(it, "слово", "слова", "слов")}" else null },
            t.patterns.let { if (it > 0) "$it ${plural(it, "шаблон", "шаблона", "шаблонов")} предложений" else null },
        )
        return if (play.isNotEmpty()) "Учим: ${play.joinToString(", ")}"
        else "Новое: " + t.fresh.map { when (it) { Strand.WORDS -> "слова"; Strand.KANJI -> "кандзи"; Strand.PATTERNS -> "предложения"; else -> "буквы" } }.distinct().joinToString(", ")
    }

    const val plan = "Что учим"
    const val planAbout = "Кнопка «Учить» смешивает эти темы в одном раунде: буквы, слова, кандзи и предложения вместе. Уроки с сэнсэем идут отдельно."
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
        val w = Ways.of(s)
        if (k == Strand.IDEAS || k == Strand.GRAMMAR) return Level.talks(s).later.firstOrNull { it.strand == k }?.let { "«${it.title}». ${needs(it, s)}" } ?: "Всё пройдено"
        val l = Course.items(k, s).filter { !it.met(s) }
        return w.lesson(l)?.let { lessonFirst(Lessons.byId.getValue(it.key)) } ?: l.minByOrNull { w.way(it).size }?.let { missing(w.way(it)) } ?: "Всё пройдено"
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
    const val studySettings = "Учёба"
    const val letters = "Букв в игре одновременно"
    const val lettersAbout = "Выучили одну — придёт следующая."
    const val cards = "Карточек в раунде"
    const val cardsAbout = "Считаются все: показать новую букву — тоже карточка."
    const val voices = "Голоса в уроках"
    const val aloud = "Вслух"
    const val silent = "Молча"
    const val voicesAbout = "Русский текст читает русский голос, японские слова — японский. Оба встроены в телефон, игра переключает их сама."
    fun voicesFound(ru: Boolean, ja: Boolean) = if (ru && ja) "Оба голоса на месте" else "Не хватает: " + listOfNotNull(if (ru) null else "русского", if (ja) null else "японского").joinToString(" и ") + ". Нажмите кнопку, выберите движок Google и загрузите язык."
    const val voicesOpen = "Голоса телефона"
    const val account = "Аккаунт"
    const val noAccount = "Вы играете без аккаунта. Всё хранится только на этом телефоне: удалите игру — пропадёт и ферма, и японский."
    const val signIn = "Войти"
    const val accountSoon = "Вход ещё не готов. С ним прогресс можно будет перенести на другой телефон."
    fun version(v: String) = "Версия $v"
    const val sources = "Источники"
    const val privacy = "Конфиденциальность"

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
    /** What is missing before the lesson, or before a pattern. */
    fun needs(l: Lesson, s: Save) = missing(Ways.of(s).way(l.item))
    fun needs(p: Pattern, s: Save) = missing(Ways.of(s).way(p.item))
    /** All that is still on the way, in short: «Осталось: буквы が く · слова «студент», «учитель» · урок «Две чёрточки»». */
    fun missing(w: Ways.View.Way): String {
        fun of(k: Sort) = w.items.filter { it.sort == k }.map { it.key }
        fun some(l: List<String>, n: Int, one: String, few: String, many: String) = l.take(n).joinToString(", ") { "«$it»" } + (l.size - n).let { if (it > 0) " и ещё $it ${plural(it, one, few, many)}" else "" }
        val parts = listOfNotNull(
            of(Sort.LESSON).let { l -> if (l.isEmpty()) null else (if (l.size == 1) "урок " else "уроки ") + some(l.map { Lessons.byId.getValue(it).title }, 2, "урок", "урока", "уроков") },
            (of(Sort.SIGN)).let { l -> if (l.isEmpty()) null else if (l.size > 8) "${l.size} ${plural(l.size, "буква", "буквы", "букв")}" else (if (l.size == 1) "буква " else "буквы ") + l.joinToString(" ") },
            of(Sort.WORD).let { l -> if (l.isEmpty()) null else (if (l.size == 1) "слово " else "слова ") + some(l.map { brief(Words.byId.getValue(it)) }, 3, "слово", "слова", "слов") },
            of(Sort.KANJI).let { l -> if (l.isEmpty()) null else "кандзи " + l.take(8).joinToString(" ") },
            w.more.let { if (it > 0) "ещё $it ${plural(it, "буква", "буквы", "букв")}, любых" else null },
        )
        return "Осталось: " + parts.joinToString(" · ")
    }
    /** The word's meaning without the explanations. */
    private fun brief(w: Word) = w.ru.substringBefore(" (").substringBefore(';').substringBefore(',')
    fun percent(x: Float) = if (x > 0 && x < .01f) "<1%" else "${(x * 100).toInt()}%"
    const val wayToN5 = "пути к N5, начальному уровню"
    fun strand(k: Strand) = when (k) { Strand.HIRAGANA -> "Хирагана"; Strand.KATAKANA -> "Катакана"; Strand.WORDS -> "Слова"; Strand.GRAMMAR -> "Грамматика"; Strand.KANJI -> "Кандзи"; Strand.PATTERNS -> "Предложения"; Strand.IDEAS -> "Понятия" }
    fun strandSign(k: Strand) = when (k) { Strand.HIRAGANA -> "あ"; Strand.KATAKANA -> "ア"; Strand.WORDS -> "語"; Strand.GRAMMAR -> "法"; Strand.PATTERNS -> "文"; Strand.KANJI -> "漢"; Strand.IDEAS -> "心" }
    const val goals = "К чему идём"
    const val goalsAbout = "Порядка нет: буквы и слова, которых не хватает до ближайших целей, приходят раньше остальных."
    fun goal(x: Item) = if (x.sort == Sort.LESSON) "Урок «${Lessons.byId.getValue(x.key).title}»" else "Предложения «${Patterns.byId.getValue(x.key).title}»"
    const val talksNow = "Уроки: можно сейчас"
    const val talksLater = "Уроки: откроются позже"
    const val talksDone = "Уроки: пройдены"
    const val patternsAbout = "На место цветных клеток встают слова, которые вы выучили, и предложение каждый раз новое."
    const val patternsFree = "Без урока"
    fun taken(n: Int, all: Int) = "Пройдено $n из $all"
    const val grammarAbout = "Вся грамматика N5. Нажмите на правило, чтобы прочитать о нём. Уроки есть пока не ко всем."
    const val lessonLater = "урок впереди"
    const val onlyArticle = "статья"

    // ---------------------------------------------------------------- the farm

    const val newLand = "Наша земля!"
    const val landTitle = "Купить этот участок?"
    const val landNote = "Земля останется вашей насовсем, сейте на ней что хотите. Цены растут отдельно: заплатите монетами — в лепестках следующий участок не подорожает, и наоборот."
    const val notNow = "Не сейчас"
    const val close = "Закрыть"
    fun clock(ms: Long): String { val s = (ms + 999) / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

    const val seeds = "Семена"
    const val seedsTitle = "Лавка семян"
    const val seedsNote = "Купленное ляжет в мешочек. Одно семя — один участок."
    const val bag = "Мешочек с семенами"
    const val bagNote = "Возьмите, что хотите сеять."
    const val bagEmpty = "Пусто. Семена продаются в лавке."
    const val toShop = "В лавку"
    const val toBag = "К мешочку"
    fun inBag(n: Int) = "в мешочке: $n"
    fun sowing(x: Seed, n: Int) = "${x.ru.replaceFirstChar { it.uppercase() }}, осталось $n. Нажмите на пустой участок или ведите пальцем."
    const val putAway = "Убрать"
    const val handful = "Горсть риса от бабушки"
    const val handfulNote = "Монет нет, семян тоже. С пустыми руками никто не останется."
    const val takeHandful = "Взять"
    private fun coins(n: Int) = "$n ${plural(n, "монета", "монеты", "монет")}"
    fun cropNote(c: Crop, s: Save) = "${Farm.growMs(s, c).let { if (it % 60_000 == 0L) "${it / 60_000} мин" else clock(it) }} · с участка ${c.harvest}, это ${coins(c.worth.roundToInt())}"
    fun fineNote(x: Seed) = "с участка ${x.harvest} вместо ${x.crop.harvest}"
    fun lacks(n: Int) = "для заказов не хватает $n"
    fun opensAfter(x: Mission) = "откроет миссия: ${x.amount} ${x.crop.ru.many}"
    fun ripeIn(ms: Long) = if (ms > 0) "Созреет через ${clock(ms)}" else "Уже созрело!"
    fun gives(x: Seed) = "Урожай с участка: ${x.harvest}"
    const val dig = "Перекопать"
    const val digNote = "Если перекопать, то, что растёт, пропадёт, зато можно сразу посеять другое."

    // ---------------------------------------------------------------- the orders and the missions

    const val orders = "Заказы"
    const val barn = "В амбаре"
    const val deliver = "Отдать"
    const val another = "Другой"
    const val hurry = "Дорастить сейчас"
    const val callNow = "Позвать сейчас"
    const val askNow = "Спросить сейчас"
    fun orderIn(ms: Long) = "Новый заказ через ${clock(ms)}"
    fun askIn(ms: Long) = "Пока ничего не нужно. Следующая просьба через ${clock(ms)}"
    const val forMoney = "Из города"
    const val forFriends = "Друзья"
    const val townOrders = "Заказы из города"
    /** Who buys, and why. */
    fun customer(c: Customer): Pair<String, String> = when (c) {
        Customer.ONIGIRI -> "Лавка онигири" to "К обеду выстроится очередь."
        Customer.SCHOOL -> "Школьная столовая" to "Сегодня дежурит третий класс, повар волнуется."
        Customer.INN -> "Гостиница у источника" to "Гости выходят из воды голодные."
        Customer.STATION -> "Буфет на станции" to "Поезд стоит четыре минуты, надо успеть."
        Customer.TEAHOUSE -> "Чайная" to "К чаю нужно что-то ещё, кроме чая."
        Customer.SHOP -> "Деревенский магазин" to "Полка пустая, кот на ней спит."
        Customer.HOTEL -> "Отель «Хризантема»" to "Шеф-повар в высоком колпаке требует самое свежее."
        Customer.FIRM -> "Торговый дом «Сосна»" to "Закупают оптом. Печать на договоре больше самого договора."
    }

    fun neighbour(n: Neighbour) = when (n) { Neighbour.TANAKA -> "Танака-сан"; Neighbour.KENTA -> "Кэнта"; Neighbour.NATSU -> "Нацу" }
    fun neighbourIs(n: Neighbour) = when (n) { Neighbour.TANAKA -> "соседка"; Neighbour.KENTA -> "почтальон"; Neighbour.NATSU -> "водит грузовик" }
    private fun asks(n: Neighbour) = when (n) {
        Neighbour.TANAKA -> listOf("Внуки приехали. Все пятеро, и все голодные.", "Затеяла соленья на зиму. Бочка есть, а класть нечего.", "Сегодня у нас собрание соседок. Без угощения не расходятся.", "Внук вырос на три сантиметра. Теперь ест за двоих.")
        Neighbour.KENTA -> listOf("Весь день на велосипеде, а обед опять забыл дома.", "Везу посылку маме в город. Хочу положить что-нибудь отсюда.", "На почте пьют чай ровно в три. С пустыми руками неудобно.", "Собака у мельницы пропускает только с угощением.")
        Neighbour.NATSU -> listOf("Два часа до города, а в бардачке только карта и жвачка.", "Обещала бабушке привезти что-нибудь из вашей деревни.", "Механик починил Момо и денег не взял. Хочу отблагодарить.", "На стоянке у перевала сегодня ужинаем вскладчину. С меня овощи.")
    }
    fun ask(n: Neighbour, a: Ask) = asks(n).let { it[a.line % it.size] }
    /** What the neighbour gives at this level. */
    fun gift(n: Neighbour, level: Int): String { val k = Neighbours.gift(n, level); return when (n) { Neighbour.TANAKA -> "Всё созревает на $k% быстрее"; Neighbour.KENTA -> "Заказы из города дороже на $k%"; Neighbour.NATSU -> "Новые заказы из города приходят на $k% быстрее" } }
    fun friendship(n: Int) = "Уровень $n"
    const val topLevel = "Дружнее некуда"
    fun comes(n: Neighbour, s: Save) = if (s.deliveries == 0) "Пока присматривается. Отдайте первый заказ из города." else "Попросит о чём-нибудь после миссии ${n.after}."
    fun levelTitle(n: Neighbour, level: Int) = "${neighbour(n)}: уровень $level"
    const val chat = "Поболтать"
    const val chatAsk = "О чём спросить?"
    const val chatOn = "Дальше"
    const val chatMore = "Спросить ещё"
    const val bye = "До встречи"
    fun chatLater(n: Int) = "Ещё ${talks(n)} — когда подружитесь ближе."
    private fun talks(n: Int) = "$n ${plural(n, "разговор", "разговора", "разговоров")}"
    const val natsu = "Нацу привозит заказы из города и забирает урожай."
    fun line(text: String, s: Save) = Talk.called(text, s.name.trim())
    private fun stories(n: Neighbour) = when (n) {
        Neighbour.TANAKA -> listOf(
            "Поставлю вам на поле своё пугало. Оно старое, зато вороны с ним здороваются.", "Покажу, как я вымачиваю семена. Мужу не говорила, а вам скажу.", "Внуки нарисовали вашу ферму. Дом вышел больше горы.",
            "Я теперь всем говорю: это не новенькие, это наши.", "Ключ от моего сарая под цветочным горшком. Берите что нужно, не спрашивайте.")
        Neighbour.KENTA -> listOf(
            "Поставил у вас почтовый ящик. Теперь хорошие заказы приходят прямо сюда.", "Я показал ваши овощи во всех гостиницах по дороге. Совершенно случайно.", "В городе спрашивали, чьё это. Я так гордился, будто сам растил.",
            "Начальник станции теперь машет мне флажком и просит привезти от вас ещё.", "Меня звали работать в Токио. Остаюсь: где ещё так кормят?")
        Neighbour.NATSU -> listOf(
            "Поставила у дороги ваш флаг. Теперь вас видно ещё с перевала.", "Нашла дорогу покороче, мимо старой мельницы. Момо в восторге, рессоры не очень.", "Гостиницы теперь звонят мне сами, и очень рано. Спрашивают, что у вас сегодня созрело.",
            "Предлагали маршрут полегче, по ровному. Отказалась: там никто не машет вслед.", "Момо теперь сам сворачивает к вам. Ну ладно, это я. Но он не против.")
    }
    fun story(n: Neighbour, level: Int) = stories(n)[level - 1]
    const val thanks = "Спасибо!"

    // ---------------------------------------------------------------- the troubles

    fun trouble(t: Trouble) = when (t.kind) {
        TroubleKind.TANUKI -> "Тануки стащил из амбара урожай! Ловите его: нажмите ${t.marks[0].taps} ${plural(t.marks[0].taps, "раз", "раза", "раз")}."
        TroubleKind.CROWS -> "Вороны на поле! Нажмите на каждую. Согнали ${t.caught} из ${t.marks.size}."
        TroubleKind.LAUNDRY -> "Ветер унёс бельё Танаки-сан! Ловите на лету. Поймано ${t.caught} из ${t.marks.size}."
    }
    fun troubleOver(t: Trouble): String { val n = Troubles.gain(t); return when (t.kind) {
        TroubleKind.TANUKI -> t.loot!!.let { (c, k) -> if (t.caught > 0) "Поймали! Тануки поклонился, всё вернул и добавил своего: ${c.ru.what}, $k." else "Убежал, и с ним ${c.ru.what}, $k. Ничего, ему тоже надо ужинать." }
        TroubleKind.CROWS -> if (t.caught == 0) "Вороны посидели и улетели. Кажется, над нами смеялись." else "Вороны улетели и обронили ${coins(n)}." + if (t.caught == t.marks.size) " Все до одной!" else ""
        TroubleKind.LAUNDRY -> if (t.caught == 0) "Бельё улетело за реку. Танака-сан вздохнула." else "Танака-сан благодарит: плюс $n ${plural(n, "сердечко", "сердечка", "сердечек")}."
    } }

    const val mission = "Миссия"
    fun missionTitle(x: Mission) = "Вырастить ${x.amount} ${x.crop.ru.many}"
    fun missionText(x: Mission) = when (x.crop) {
        Crop.RICE -> "Семья ест рис каждый день, да и соседи просят. Считается всё, что собрано с полей: продавать можно смело."
        Crop.DAIKON -> "Дайкон хрустит, солится и варится. Я знаю двадцать блюд из него и хочу проверить, все ли помню."
        Crop.STRAWBERRY -> "Внучка обещала подруге в Токио целую коробку. Правда, половину ягод она съедает на грядке."
        Crop.SOY -> "Из сои делают тофу, мисо и соевый соус. Без неё на кухне остаются одни палочки."
        Crop.WASABI -> "Васаби растёт только в чистой проточной воде. Наш ручей ему понравился, считайте это комплиментом."
        Crop.WATERMELON -> "Арбуз положим в ручей, пусть остынет. А потом завяжем папе глаза, дадим палку, и пусть попробует попасть."
        Crop.TEA -> "Первый чай собирают на восемьдесят восьмой день весны. Говорят, кто его выпьет, проживёт долго. Я пью каждый год."
    }
    fun missionCount(done: Int, all: Int) = "Собрано $done из $all"
    fun opens(c: Crop) = "Откроется: ${c.ru.what}"
    const val newCrop = "Новое растение!"
    // what the family gets for petals; what is told about each thing is in village/treats.txt
    fun savingFor(t: Treat) = "На ${Treats.page(t).short}"
    const val choose = "Выбрать"
    fun chosen(x: Style) = "Куплено: «${x.name}»"
    const val treatsLeft = "Обновки для семьи"
    fun petalsShort(n: Int) = "Не хватает ${short(n)}. Их дают за верные ответы."
    const val buyTreat = "Купить"
    const val toMission = "Назад"
    const val take = "Открыть"
    const val missionsOver = "Все растения открыты"

    const val newWord = "Новое слово"
    const val whatMeans = "Что это значит?"
    const val howSay = "Как это по-японски?"
    /** A letter on a tile: the small っ and the long ー have no sound of their own. */
    fun letter(t: String) = if (t == "っ" || t == "ッ") "пауза" else if (t == "ー") "долго" else Kiriji.of(t)
    const val buildIt = "Соберите слово"
    const val next = "Дальше"
    const val gotIt = "Запомнили"
    val right = listOf("Верно!", "Отлично!", "Так держать!", "Молодцы!")
    fun wrong(kiriji: String, ru: String) = "$kiriji — $ru"
    const val comesBack = "Ничего страшного, ещё вернётся."
    /** The sentence went wrong by these words: they come in the cards again. */
    fun missed(l: List<Word>) = (if (l.size == 1) "Подвело слово " else "Подвели слова ") + l.joinToString(" и ") { "«${it.kiriji}»" } + ". Ещё вернётся."
    const val roundOver = "Раунд пройден!"
    const val newWords = "Новые слова"
    const val newPhrases = "Новые шаблоны"
    const val newPhrase = "Новый шаблон"
    const val forExample = "Например"
    /** Learnt for good in this round. */
    fun learnt(n: Int) = "Выучено: $n"
    const val phraseMeans = "О чём это?"
    const val phraseBuild = "Соберите предложение"
    const val toFarm = "На ферму"

    fun note(n: Note) = when (n) {
        Note.LONG -> "Двоеточие — звук тянется вдвое дольше."
        Note.DOUBLE -> "Две согласные подряд — короткая задержка перед звуком."
        Note.SI -> "«Си», «ся» звучат мягко, ближе к «щи», «ща»."
        Note.TI -> "«Ти», «тя» звучат ближе к «чи», «чя»."
        Note.DZ -> "«Дз» — один слитный звонкий звук."
        Note.HU -> "«Фу» — лёгкий выдох: губы сблизились, зубы их не касаются. Между «ф» и «х»."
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
    const val introAlone = "Осмотреться без подсказок"

    // ---------------------------------------------------------------- the lesson

    fun stepTitle(s: Step) = when (s) {
        Step.MEET -> "Познакомьтесь с учителем"
        Step.RAIN -> "Вызовите дождь"
        Step.HARVEST -> "Соберите урожай"
        Step.ORDER -> "Отдайте заказ"
        Step.LAND -> "Купите землю"
        Step.SOW -> "Посейте рис"
        Step.SHOP -> "Купите семена"
        Step.MISSION -> "Первая миссия"
        Step.HELP -> "Загляните в ${Help.TO}"
        Step.GOAL -> "А теперь — японский"
    }
    fun stepText(s: Step) = when (s) {
        Step.MEET -> "Рис мы уже посадили, расти ему ${Crop.RICE.growMs / 60_000} минуты. А вы пока загляните в школу, кнопка справа вверху. Там Сика-сэнсэй. Учиться не надо, просто познакомьтесь."
        Step.RAIN -> "Дождь торопит всё, что растёт, на ${Balance.RAIN_MS / 60_000} минуты: рису как раз хватит. Стоит он ${koto(Balance.RAIN_KOTO)}, на первый вам подарил сэнсэй. Дальше их дают за верные ответы. Нажмите на тучку."
        Step.HARVEST -> "Золотой — значит, готов. Проведите по нему пальцем."
        Step.ORDER -> "Лавке онигири нужно ровно столько, сколько мы собрали. Нажмите на грузовик или на кнопку «Заказы», потом «Отдать»: Нацу уже греет мотор."
        Step.LAND -> "Нажмите на заросший участок рядом с полем. Земля покупается один раз и насовсем, а сеять на ней можно что угодно. Хватит и лепестков."
        Step.SOW -> "Теперь посеем новый. Горсть семян у нас есть. Нажмите на пустую землю: откроется мешочек. Возьмите рис, а потом ведите пальцем по пустым участкам."
        Step.SHOP -> "Горсть кончилась, дальше семена покупаем. Нажмите «Семена» слева, потом «В лавку». Купите рис, возьмите его из мешочка и посейте на новом участке."
        Step.MISSION -> "Слева вверху — наше большое дело: вырастить ${Missions.all[0].amount} риса. Считается всё, что собрали, даже если уже увезли. Справимся — посадим что-нибудь новое."
        Step.HELP -> "Внучка записала сюда всё важное: как играть, буквы, грамматику, экзамен. Есть поиск. Просто откройте и полистайте."
        Step.GOAL -> "Вот и вся ферма. Пока рис растёт, жмите «Учить»: Сика-сэнсэй начнёт с самого простого. В школе видно весь путь, а почитать для себя — это в библиотеку, к Нэко-сан."
    }
    /** What is going on with the step right now; null — nothing to add. */
    fun stepLive(step: Step, s: Save, now: Long): String? {
        val looks = s.plots.indices.map { Farm.look(s, it, now) }
        return when (step) {
            Step.RAIN -> if (s.koto < Balance.RAIN_KOTO) "Лепестков ${s.koto} из ${Balance.RAIN_KOTO}: ещё один раунд" else if (Look.GROWING !in looks) "Рис успел созреть сам: сначала соберите его" else null
            Step.HARVEST -> looks.count { it == Look.RIPE }.let { if (it > 0) "Осталось собрать: $it" else null }
            Step.ORDER -> s.orders.firstOrNull()?.let { o -> if (Orders.ready(s, o, now)) null else "Нужно " + o.goods.entries.joinToString { (c, n) -> "${c.ru.of} $n, в амбаре ${s.has(c)}" } }
            Step.LAND -> "Участок стоит ${koto(s.landKoto)}, у вас ${s.koto}"
            Step.SHOP -> if (s.bag.values.sum() == 0) "Рис стоит ${coins(Seed(Crop.RICE).coins)}, у вас ${s.coins}" else "Семена есть. Осталось засеять: ${looks.count { it == Look.BARE }}"
            Step.SOW -> looks.count { it == Look.BARE }.let { if (it > 0) "Осталось засеять: $it" else null }
            else -> null
        }
    }
    const val understood = "Понятно"
    const val skipLesson = "Пропустить"

    // ---------------------------------------------------------------- the alphabet

    fun signsKnown(n: Int, all: Int) = "Знакомо $n из $all основных знаков"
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
    const val kun = "японское чтение"
    const val on = "китайское"
    fun trace(ask: String) = "Обведите: «$ask»"
    fun strokeOf(i: Int, n: Int, shown: Boolean) = "Черта $i из $n" + if (shown) ": ведите от розовой точки" else ""
    const val traced = "Получилось!"
    const val write = "Напишите по памяти"
    const val howRead = "Как это читается?"
    const val whichSign = "Какая это буква?"
    /** A life for the line of the stroke. */
    const val forgot = "Не помню"
    const val forgotAbout = "подсказать черту"
    const val onceMore = "Ещё раз"
    const val newSigns = "Новые знаки"

    /** How the writing ended. */
    fun wrote(slips: Int, done: Boolean) = when { !done -> "Не вышло, бывает. Посмотрите, как надо."; slips == 0 -> "Сразу и без ошибок!"; slips == 1 -> "Вышло, с одной ошибкой."; else -> "Дописали, на последней жизни." }
    /** After a slip: a life is gone, the line has come. */
    const val lineGiven = "Вот эта черта, обведите."
    const val lastTry = "Ещё одна попытка."
    /** After a stroke that is right but not in its turn, from the wrong end or in another place: it costs nothing. */
    const val lifeStays = "Жизнь цела."
    const val traceIt = "Обвести"
    /** The level of a sign, in a word. */
    fun signLevel(l: Int) = when { l >= Ladder.LEARNT -> "Выучено"; l == Ladder.SHAKY -> "Пишете с ошибками"; l == Ladder.TRACED -> "Обвели, пора писать самим"; else -> "Посмотрели, пора обвести" }

    /** Why the stroke just drawn is gone. */
    fun remark(r: Remark) = when (r) {
        Remark.ORDER -> "Черта верная, но её очередь позже. Сейчас нужна другая."
        Remark.BACKWARDS -> "Черта та, но ведут её в другую сторону."
        Remark.ASIDE -> "Черта та, но место у неё другое."
        Remark.JOINED -> "Здесь две черты: оторвите палец."
        Remark.SHORT -> "Доведите черту до конца."
        Remark.WRONG -> "Здесь черта другой формы."
    }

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
