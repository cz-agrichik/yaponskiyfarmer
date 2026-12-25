package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Classroom
import angr.yaponskiyfarmer.core.art.Teachers
import angr.yaponskiyfarmer.core.help.Help
import angr.yaponskiyfarmer.core.learn.Words
import angr.yaponskiyfarmer.core.school.Ask
import angr.yaponskiyfarmer.core.school.Board
import angr.yaponskiyfarmer.core.school.BoardCell
import angr.yaponskiyfarmer.core.school.BoardWord
import angr.yaponskiyfarmer.core.school.Chalk
import angr.yaponskiyfarmer.core.school.Line
import angr.yaponskiyfarmer.core.school.Mood
import angr.yaponskiyfarmer.core.school.Option
import angr.yaponskiyfarmer.core.school.Talk
import kotlin.math.sin

private val Wall = Color(0xFFFFF1D6)
private val ChalkWhite = Color(0xFFF7FBF5)
private val ChalkMark = Color(0xFFFFE07A)
private val ChalkSoft = Color(0xFFBFE0CF)
private val ChalkNote = Color(0xFFF9C6D3)

/** A lesson: above — the blackboard and the teacher, below — the chat with him: all that was said and what may be answered. Nothing else is on the screen. */
@Composable
fun LessonScreen(m: GameModel) {
    val t = m.talk ?: return
    if (t.over) LessonOver(m, t) else Lesson(m, t)
}

@Composable
private fun Lesson(m: GameModel, t: Talk) {
    // the line writes itself; a tap shows it whole, the next one goes on
    val said = t.log.last()
    val line = remember(said) { chalked(said.text) }
    var shown by remember(said) { mutableIntStateOf(0) }
    var whole by remember(said) { mutableStateOf(false) }
    LaunchedEffect(said) { val start = withFrameMillis { it }; while (!whole && shown < line.length) withFrameMillis { shown = ((it - start) * LETTERS / 1000).toInt() } }
    val ready = whole || shown >= line.length
    // the voices: the line at once as it appears; an answer in Japanese is heard before what the teacher says to it
    val voiced = m.voice.ready || m.voice.russian
    LaunchedEffect(said, m.save.aloud) { if (m.save.aloud) m.voice.read(t.log.getOrNull(t.log.size - 2)?.takeIf { it.mine }?.aloud.orEmpty() + said.aloud) }
    DisposableEffect(Unit) { onDispose { m.voice.hush() } }
    val tap = { if (!ready) whole = true else if (t.options.isEmpty() && t.ask == null) m.listen(t) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Wall).safeDrawingPadding()) {
        val low = (maxHeight * .47f).coerceIn(250.dp, 400.dp)
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Scene(m, t, Modifier.weight(1f).fillMaxHeight(), tap)
            Column(Modifier.weight(1f).fillMaxHeight()) { Top(m, t, voiced); Words(m, t, line, if (ready) line.length else shown, ready, Modifier.weight(1f), tap) }
        } else Column(Modifier.fillMaxSize()) {
            Top(m, t, voiced)
            Scene(m, t, Modifier.weight(1f).fillMaxWidth(), tap)
            Words(m, t, line, if (ready) line.length else shown, ready, Modifier.height(low), tap)
        }
    }
}
private const val LETTERS = 60   // a second

@Composable
private fun Top(m: GameModel, t: Talk, voiced: Boolean) = Row(Modifier.fillMaxWidth().padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    RoundButton("×") { m.back() }
    Box(Modifier.weight(1f).height(12.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxHeight().fillMaxWidth(t.part.coerceIn(.02f, 1f)).clip(CircleShape).background(Leaf)) }
    // the teacher speaks or is silent
    if (voiced) Box(Modifier.size(44.dp).clip(CircleShape).background(if (m.save.aloud) Color(0xFFE3F1F8) else Color(0xFFF1E9E4)).clickable(role = Role.Switch) { m.setAloud(!m.save.aloud) }, Alignment.Center) { Icon(Art.soundIcon, 26.dp, Modifier.alpha(if (m.save.aloud) 1f else .3f)) }
}

/** The classroom with the blackboard. */
@Composable
private fun Scene(m: GameModel, t: Talk, modifier: Modifier, tap: () -> Unit) = BoxWithConstraints(modifier.clickable(interactionSource = null, indication = null, onClick = tap)) {
    val w = maxWidth.value; val h = maxHeight.value
    val room = remember(w, h) { Classroom(w, h) }
    var ms by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { ms = it } }
    Canvas(Modifier.fillMaxSize()) {
        val k = density
        sprite(room.back, 0f, 0f, k)
        val sway = sin(ms % 100_000 / 700f)
        sprite(Teachers.portrait(t.lesson.teacher, t.say.mood), room.teacherX * k, (room.teacherY + sway * 1.2f) * k, room.scale * k, sway * .012f)
        sprite(room.front, 0f, 0f, k)
    }
    val board = t.board ?: return@BoxWithConstraints
    Box(Modifier.offset(room.left.dp, room.top.dp).size((room.right - room.left).dp, (room.bottom - room.top).coerceAtLeast(1f).dp), Alignment.Center) {
        BoardView(m, board, room.right - room.left - 16, room.bottom - room.top - 10)
        val say = board.rows.flatten().filter { it.japanese }.joinToString("、") { it.say }
        if (m.voice.ready && say.isNotEmpty()) Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(40.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable(role = Role.Button) { m.voice.say(say) }, Alignment.Center) { Icon(Art.soundIcon, 24.dp) }
    }
}

/** Everything on the board as large as it fits (Chalk). The size is in dp, not sp: the board doesn't grow with the phone's font. */
@Composable
private fun BoardView(m: GameModel, b: Board, w: Float, h: Float) {
    val size = remember(b, w, h) { Chalk.size(b, w, h) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Chalk.gapRow(b, size).dp)) {
        for (row in b.rows) Row(horizontalArrangement = Arrangement.spacedBy(Chalk.gapCell(size).dp), verticalAlignment = Alignment.Top) {
            for (c in row) Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = c.japanese && m.voice.ready) { m.voice.say(c.say) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Chalk.gapWord(size).dp)) { for (x in c.words) BoardWordView(x, size) }
                c.note?.let { Chalked(it, Chalk.note(b), ChalkNote) }
            }
        }
    }
}

@Composable
private fun BoardWordView(x: BoardWord, size: Float) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val color = if (x.mark) ChalkMark else ChalkWhite
    val parts = x.ja?.parts
    if (parts == null || parts.all { it.second == null }) Chalked(x.text, size, color) else Row(verticalAlignment = Alignment.Bottom) {
        for ((text, ruby) in parts) Column(horizontalAlignment = Alignment.CenterHorizontally) { if (ruby != null) Chalked(ruby, Chalk.ruby(size), ChalkSoft); Chalked(text, size, color) }
    }
    Chalked(x.kiriji ?: "", Chalk.under(size), if (x.mark) ChalkMark else ChalkSoft)
}
/** The line's height is exactly what Chalk counted, whatever the font thinks. */
@Composable
private fun Chalked(text: String, size: Float, color: Color) {
    val s = with(LocalDensity.current) { size.dp.toSp() }
    Text(text, color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, style = LocalTextStyle.current.copy(fontSize = s, lineHeight = s * Chalk.LINE, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)))
}

/** The chat: everything said so far — the teacher on the left, the player on the right — and under it what may be answered. */
@Composable
private fun Words(m: GameModel, t: Talk, line: AnnotatedString, shown: Int, ready: Boolean, modifier: Modifier, tap: () -> Unit) {
    val scroll = rememberScrollState()
    // whatever is added below, the chat goes down to it; what is above can be read again at any time
    LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { if (it != Int.MAX_VALUE) scroll.animateScrollTo(it) } }
    Column(modifier.fillMaxWidth().background(ChatBack).clickable(interactionSource = null, indication = null, onClick = tap).verticalScroll(scroll).padding(12.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            t.log.forEachIndexed { i, x ->
                val now = i == t.log.size - 1
                if (x.mine) Mine(x) else Theirs(m, t, x, first = i == 0 || t.log[i - 1].mine) {
                    // the letters not said yet are there, only unseen: the bubble doesn't grow line by line
                    val text = if (now) line else remember(x) { chalked(x.text) }
                    val seen = if (now) shown else text.length
                    Text(remember(text, seen) { buildAnnotatedString { append(text); if (seen < text.length) addStyle(SpanStyle(color = Color.Transparent), seen, text.length) } }, color = Ink, fontSize = 16.sp, lineHeight = 21.sp)
                }
            }
            if (ready) Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                t.question?.let { Label(it, 15.sp, bold = true, color = InkSoft, modifier = Modifier.padding(horizontal = 8.dp)) }
                for (o in t.options) Reply(o) { m.reply(t, o) }
                val ask = t.ask
                if (ask != null) NameAnswer(m, t, ask)
                else if (t.options.isEmpty()) Candy({ m.listen(t) }, Modifier.align(Alignment.End).width(150.dp), Leaf, LeafDark) { Label(Texts.next, 17.sp, bold = true, color = Color.White) }
            }
        }
    }
}
private val ChatBack = Color(0xFFFFE9C7)

/** The teacher's bubble; over the first of several in a row — who is speaking. */
@Composable
private fun Theirs(m: GameModel, t: Talk, x: Line, first: Boolean, text: @Composable () -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
    if (first) TeacherFace(t.lesson.teacher, Mood.CALM, 34.dp, Color.White, Modifier.align(Alignment.Top)) else Spacer(Modifier.width(34.dp))
    Column(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(if (first) 5.dp else 18.dp, 18.dp, 18.dp, 18.dp)).background(Color.White).padding(13.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        if (first) Label(Texts.teacher(t.lesson.teacher), 12.sp, bold = true, color = Pink)
        text()
    }
    // any line can be heard again
    if (m.voice.ready || m.voice.russian) Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0x99FFFFFF)).clickable(role = Role.Button) { m.voice.read(x.aloud) }, Alignment.Center) { Icon(Art.soundIcon, 18.dp) } else Spacer(Modifier.width(30.dp))
}

/** The player's bubble. */
@Composable
private fun Mine(x: Line) = Row(Modifier.fillMaxWidth().padding(start = 60.dp), horizontalArrangement = Arrangement.End) {
    Column(Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp)).background(Pink).padding(13.dp, 8.dp)) {
        val ja = x.ja
        if (ja == null) Text(x.text.replace("**", ""), color = Color.White, fontSize = 16.sp, lineHeight = 21.sp)
        else { Label(ja.words.joinToString(" ") { it.text }, 19.sp, bold = true, color = Color.White); Label(ja.words.joinToString(" ") { it.kiriji ?: it.text }, 13.sp, color = Color.White.copy(alpha = .9f)) }
    }
}

/** «What is your name?» — a field, and a way to keep it a secret. */
@Composable
private fun NameAnswer(m: GameModel, t: Talk, ask: Ask) {
    var name by rememberSaveable { mutableStateOf(m.save.name) }
    val clean = name.trim()
    NameField(name, { name = it.take(GameModel.NAME_MAX) }, Color.White) { if (clean.isNotEmpty()) m.tell(t, clean) }
    Candy({ m.tell(t, clean) }, Modifier.fillMaxWidth(), enabled = clean.isNotEmpty()) { Label(Talk.called(ask.told.first, clean.ifEmpty { "…" }), 17.sp, bold = true, color = if (clean.isEmpty()) InkSoft else Color.White) }
    Label(ask.secret.first, 15.sp, color = InkSoft, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable(role = Role.Button) { m.tell(t, "") }.padding(8.dp))
}

/** What the player may say. A question on the way is a little paler: it isn't the way on. */
@Composable
private fun Reply(o: Option, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (o.aside) Color(0xFFFFFBF7) else PinkSoft).border(2.dp, if (o.aside) Color(0xFFEAD9C4) else Pink.copy(alpha = .55f), RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(14.dp, 11.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val ja = o.ja
    if (ja == null) Text(chalked(o.text), color = Ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = if (o.aside) FontWeight.Medium else FontWeight.ExtraBold)
    else Column { Label(ja.words.joinToString(" ") { it.text }, 20.sp, bold = true); Label(ja.words.joinToString(" ") { it.kiriji ?: it.text }, 14.sp, color = InkSoft) }
}

/** **words** in pink. */
private fun chalked(text: String): AnnotatedString = buildAnnotatedString { text.split("**").forEachIndexed { i, x -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = PinkDark)) { append(x) } else append(x) } }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonOver(m: GameModel, t: Talk) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(16.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        TeacherFace(t.lesson.teacher, Mood.HAPPY, 150.dp)
        Label(Texts.lessonOver + Texts.san(m.save), 24.sp, bold = true, align = TextAlign.Center)
        Label("«${t.lesson.title}»", 17.sp, color = InkSoft, align = TextAlign.Center)
        if (m.earned > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Art.kotoIcon, 34.dp); Label("+${Texts.koto(m.earned)}", 22.sp, bold = true, color = Pink) }
        val words = t.lesson.words.mapNotNull { Words.byId[it] }.filter { it.id in m.save.wanted }
        if (words.isNotEmpty()) { Label(Texts.wordsCome, 14.sp, color = InkSoft); for (w in words) Label("${w.kiriji} — ${w.ru}", 17.sp, align = TextAlign.Center) }
        if (t.lesson.help.isNotEmpty()) {
            Label(Texts.readMore, 14.sp, color = InkSoft)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (id in t.lesson.help) Help.article(id)?.let { a -> Label(a.title, 14.sp, bold = true, color = SkyDark, modifier = Modifier.clip(CircleShape).background(Color.White).clickable(role = Role.Button) { m.openHelp(id) }.padding(13.dp, 8.dp)) }
            }
        }
    }
    Box(Modifier.padding(top = 10.dp).widthIn(max = 420.dp)) { NextButtons(m, onward = true) }
}

/** After a lesson or a round: home, or on along the course. [onward] — which of the two is the main one. */
@Composable
fun NextButtons(m: GameModel, onward: Boolean = false) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
    val task = remember(m.save) { m.task() }
    Candy({ m.home() }, Modifier.weight(1f), if (onward) Sky else Pink, if (onward) SkyDark else PinkDark) { Label(Texts.toFarm, 17.sp, bold = true, color = Color.White) }
    Candy({ m.study(task) }, Modifier.weight(1.3f), if (onward) Pink else Sky, if (onward) PinkDark else SkyDark) { Label(Texts.task(task), 15.sp, bold = true, color = Color.White, align = TextAlign.Center) }
}

@Composable
fun TeacherFace(t: angr.yaponskiyfarmer.core.school.Teacher, mood: Mood, size: Dp, back: Color = Color(0xFFFFE6BF), modifier: Modifier = Modifier) = Canvas(modifier.size(size).clip(CircleShape).background(back)) {
    val k = this.size.width / 190f
    sprite(Teachers.portrait(t, mood), this.size.width / 2, this.size.height * .62f, k)
}
