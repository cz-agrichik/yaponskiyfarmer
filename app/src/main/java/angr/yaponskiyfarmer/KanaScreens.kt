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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.write.Shapes
import angr.yaponskiyfarmer.core.write.Writing
import kotlinx.coroutines.delay

/** The table of an alphabet: what is known, the next lesson; a tap on a sign opens its page. */
@Composable
fun AlphabetScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val a = m.alphabet
    val s = m.save
    Header(Texts.alphabet, { m.back() }, Texts.signsKnown(Kana.plain(a).count { it.text in s.signs }, 46)) { RoundButton("?") { m.openHelp("alphabet") } }
    Row(Modifier.padding(top = 10.dp).widthIn(max = 480.dp).fillMaxWidth().clip(CircleShape).background(Paper)) {
        for ((x, name) in listOf(Alphabet.HIRAGANA to "あ Хирагана", Alphabet.KATAKANA to "ア Катакана"))
            Box(Modifier.weight(1f).clip(CircleShape).background(if (x == a) Pink else Color.Transparent).clickable(role = Role.Button) { m.alphabet = x }.padding(10.dp), Alignment.Center) { Label(name, 16.sp, bold = true, color = if (x == a) Color.White else InkSoft) }
    }
    val task = remember(s, a) { m.task(a.strand) }
    val next = remember(s, a) { (Kana.of(a).filter { x -> s.signs[x.text]?.learnt == false } + listOfNotNull((Course.fresh(a.strand, s, listOf(a.strand)) as? SignCard)?.sign?.takeIf { Course.room(a.strand, s) > 0 })).toSet() }
    // a lesson goes before the next signs
    val lesson = if (task == null) remember(s, a) { Ways.of(s).lesson(Course.items(a.strand, s)) }?.let { Lessons.byId.getValue(it.key) } else null
    val wide = Modifier.padding(top = 10.dp).widthIn(max = 480.dp).fillMaxWidth()
    if (lesson != null) Candy({ if (lesson.open(s)) m.openLesson(lesson.id) else m.openSchool() }, wide, Gold, GoldDark) { Label(Texts.lessonFirst(lesson), 17.sp, bold = true, color = Color.White, align = TextAlign.Center) }
    else if (task != null) Candy({ m.study(task) }, wide) { Label(Texts.task(task), 18.sp, bold = true, color = Color.White, align = TextAlign.Center) }
    else Label(Texts.waits(a.strand, s), 15.sp, color = InkSoft, align = TextAlign.Center, modifier = wide)
    Column(Modifier.weight(1f).widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((kind, list) in Kana.of(a).groupBy { it.kind }) {
            if (kind != KanaKind.PLAIN) Label(if (kind == KanaKind.VOICED) Texts.voiced else Texts.small, 15.sp, bold = true, color = PinkDark, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            for (r in list.groupBy { it.row }.values) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                // three signs of a row of five stand under their vowels: や, ゆ, よ — а, у, о
                val cells = if (kind == KanaKind.PLAIN && r.size == 3) listOf(r[0], null, r[1], null, r[2]) else r
                for (x in cells) if (x == null) Spacer(Modifier.weight(1f)) else SignCell(m, x, x in next, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SignCell(m: GameModel, x: Sign, /** in play now or comes next */ next: Boolean, modifier: Modifier) {
    val level = m.save.signs[x.text]?.level ?: 0
    val open = level > 0 || Gates.shut(x, m.save) == null   // its lesson goes first
    Column(modifier.alpha(if (open) 1f else .45f).clip(RoundedCornerShape(14.dp)).background(if (level == 0) Paper else Leaf.copy(alpha = .14f + .13f * level).let { it.over(Paper) }).border(2.dp, if (next) Pink else Color.Transparent, RoundedCornerShape(14.dp)).clickable(enabled = open, role = Role.Button) { m.openSign(x.text) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(x.text, 26.sp, color = if (level == 0) InkSoft else Ink)
        Label(x.sound, 13.sp, bold = true, color = if (level == 0) InkSoft else LeafDark)
    }
}
fun Color.over(b: Color) = Color(red * alpha + b.red * (1 - alpha), green * alpha + b.green * (1 - alpha), blue * alpha + b.blue * (1 - alpha))

/** The hint with the sound in bold. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(buildAnnotatedString {
    text.split("**").forEachIndexed { i, t -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Pink)) { append(t) } else append(t) }
}, modifier, color = Ink, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)

/** One sign: how it is written, what it looks like, and a pad to practise as long as one likes. */
@Composable
fun SignScreen(m: GameModel, text: String) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val x = Kana.byText.getValue(text)
    val list = Kana.of(x.alphabet).filter { it.text == text || it.text in m.save.signs || Gates.shut(it, m.save) == null }
    val i = list.indexOf(x)
    Header("$text — ${x.ask}", { m.back() }, m.save.signs[text]?.let { Texts.signLevel(it.level) } ?: Texts.notMet) {
        list.getOrNull(i - 1)?.let { b -> RoundButton("‹") { m.turnSign(b.text) } }
        list.getOrNull(i + 1)?.let { b -> RoundButton("›") { m.turnSign(b.text) } }
    }
    Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = if (x.writable) Shapes.of(text[0]) else null
        if (shape == null) {
            Label(text, 110.sp)
            Label(x.sound, 34.sp, bold = true, color = Pink)
            Label(Texts.pair(text), 16.sp, align = TextAlign.Center)
            if (m.voice.ready) SoundButton { m.voice.say(text) }
        } else {
            var way by remember { mutableIntStateOf(0) }   // look, over the model, from memory
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(Paper)) {
                Texts.ways.forEachIndexed { n, name -> Box(Modifier.weight(1f).clip(CircleShape).background(if (n == way) Pink else Color.Transparent).clickable(role = Role.Button) { way = n }.padding(9.dp), Alignment.Center) { Label(name, 14.sp, bold = true, color = if (n == way) Color.White else InkSoft) } }
            }
            when (way) {
                0 -> { StrokeMovie(shape, Modifier.widthIn(max = 320.dp).fillMaxWidth()); if (m.voice.ready) SoundButton { m.voice.say(text) } }
                else -> { var round by remember(way) { mutableIntStateOf(0) }; key(way, round) { Writer(x.text[0], guide = way == 1) { end -> if (end != null) Candy({ round++ }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label(Texts.onceMore, 17.sp, bold = true, color = Color.White) } } } }
            }
            x.hint?.let { Hint(it) }
            if (x.kind == KanaKind.VOICED) Hint(Texts.voicedAbout)
        }
    }
}

// ---------------------------------------------------------------- writing

/** On a lower screen the faces on the cards give way to what is asked. */
val FACES = 620.dp

/** The lives as hearts: a slip takes one. */
@Composable
private fun Lives(left: Int, all: Int) = Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    for (i in 0 until all) Canvas(Modifier.size(22.dp)) {
        val w = size.width; val h = size.height
        val heart = Path().apply {
            moveTo(w * .5f, h * .92f)
            cubicTo(w * -.12f, h * .5f, w * .06f, h * .06f, w * .3f, h * .1f); cubicTo(w * .4f, h * .12f, w * .48f, h * .2f, w * .5f, h * .3f)
            cubicTo(w * .52f, h * .2f, w * .6f, h * .12f, w * .7f, h * .1f); cubicTo(w * .94f, h * .06f, w * 1.12f, h * .5f, w * .5f, h * .92f)
            close()
        }
        drawPath(heart, if (i < left) Pink else Grey)
    }
}

/**
 * A sign written stroke by stroke: over the grey one ([guide]) or from memory, with lives. [onEnd] is called once; [foot] gets null while the
 * sign isn't finished. When no lives are left, the sign writes itself. [head] — what is asked; [around] — how much of the height all this takes besides
 * the pad: the pad gets the rest, so nothing has to be scrolled with a finger that writes. On a screen that lies the pad stands on the left.
 */
@Composable
fun Writer(x: Char, guide: Boolean, onEnd: (Writing) -> Unit = {}, around: Dp = 320.dp, head: @Composable ColumnScope.() -> Unit = {}, foot: @Composable (Writing?) -> Unit) {
    var w by remember { mutableStateOf(if (guide) Writing(x) else Writing.test(x)) }
    fun turn(to: Writing) { val was = w; w = to; if (to.over && !was.over) onEnd(to) }
    val room = LocalRoom.current
    val pad = Modifier.widthIn(max = if (room.wide) (room.height - 24.dp).coerceIn(180.dp, 420.dp) else (room.height - around).coerceIn(190.dp, 380.dp)).fillMaxWidth()
    val remark = w.remark
    val text = when {
        w.over -> if (guide) Texts.traced else Texts.wrote(w.slips, w.done)
        // a right stroke at a wrong time isn't a mistake
        w.free && remark != null -> Texts.remark(remark) + if (guide) "" else " " + Texts.lifeStays
        w.show -> listOfNotNull(remark?.let { Texts.remark(it) }, Texts.lineGiven).joinToString(" ")
        remark != null -> Texts.remark(remark) + if (guide) "" else " " + Texts.lastTry
        else -> Texts.strokeOf(w.passed + 1, w.shape.strokes.size, guide)
    }
    val paper = @Composable { if (w.failed) StrokeMovie(w.shape, pad) else WritePad(w, guide, pad) { turn(it) } }
    val words = @Composable {
        Label(text, if (w.over) 19.sp else 16.sp, bold = true, color = if (w.over) { if (w.done) LeafDark else Red } else if (w.free) GoldDark else if (remark != null) Red else InkSoft, align = TextAlign.Center)
        if (!guide && !w.over && !w.show) Candy({ turn(w.hint()) }, Modifier.widthIn(max = 250.dp).fillMaxWidth(), Color(0xFFB7A8BF), Color(0xFF94859D)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Label(Texts.forgot, 15.sp, bold = true, color = Color.White); if (w.shape.strokes.size > 1) Label(Texts.forgotAbout, 12.sp, color = Color.White) }
        }
        foot(if (w.over) w else null)
    }
    if (room.wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1.1f), Alignment.Center) { paper() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { head(); if (!guide) Lives(w.left, w.lives!!); words() }
    } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { head(); if (!guide) Lives(w.left, w.lives!!); paper(); words() }
}

/** What the sign has brought: from memory it is worth the more, the fewer slips there were. */
@Composable
fun Prize(gain: Int) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Icon(Art.kotoIcon, 26.dp); Label("+$gain", 20.sp, bold = true, color = Pink) }

// ---------------------------------------------------------------- the round

@Composable
fun SignCardView(m: GameModel, card: SignCard) = when (card) {
    is SignCard.Meet -> MeetCard(m, card)
    is SignCard.Trace -> TraceCard(m, card)
    is SignCard.Choice -> SignChoice(m, card)
    is SignCard.Write -> WriteCard(m, card)
}

@Composable
private fun Next(m: GameModel, c: SignCard, text: String = Texts.next, color: Color = Pink, dark: Color = PinkDark) = Candy({ m.next(c) }, Modifier.fillMaxWidth(), color, dark) { Label(text, 19.sp, bold = true, color = Color.White) }

/** The word a sign is met in, with the sign in colour. */
@Composable
private fun Example(m: GameModel, x: Sign, w: Word) = Row(Modifier.clip(CircleShape).background(Paper).clickable(enabled = m.voice.ready, role = Role.Button) { m.voice.say(w.say) }.padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(buildAnnotatedString {
        var i = 0
        while (i < w.kana.length) if (w.kana.startsWith(x.text, i)) { withStyle(SpanStyle(color = Pink)) { append(x.text) }; i += x.text.length } else append(w.kana[i++])
    }, fontSize = 24.sp, color = Ink)
    Label("${w.kiriji}, ${w.ru}", 15.sp)
}

@Composable
private fun MeetCard(m: GameModel, c: SignCard.Meet) {
    LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    Label(Texts.newSign, 15.sp, bold = true, color = Pink)
    val shape = if (c.sign.writable) Shapes.of(c.sign.text[0]) else null
    if (shape != null) StrokeMovie(shape, Modifier.widthIn(max = (LocalRoom.current.height - 330.dp).coerceIn(150.dp, 250.dp)).fillMaxWidth()) else Label(c.sign.text, 100.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Label(c.sign.ask, 40.sp, bold = true)
        if (m.voice.ready) SoundButton { m.voice.say(c.sign.text) }
    }
    Hint(c.sign.hint ?: if (c.sign.kind == KanaKind.VOICED) Texts.voicedAbout else Texts.pair(c.sign.text))
    c.word?.let { Example(m, c.sign, it) }
    Next(m, c, if (shape != null) Texts.traceIt else Texts.gotIt)
}

@Composable
private fun TraceCard(m: GameModel, c: SignCard.Trace) {
    Writer(c.sign.text[0], guide = true, { m.voice.say(c.sign.text) }, 230.dp, { Label(Texts.trace(c.sign.ask), 20.sp, bold = true, align = TextAlign.Center) }) { end -> if (end != null) { LaunchedEffect(Unit) { delay(1200); m.next(c) }; Next(m, c, color = Leaf, dark = LeafDark) } }
}

/** From memory: the sound is said and heard, the hand writes. */
@Composable
private fun WriteCard(m: GameModel, c: SignCard.Write) {
    LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    var gain by remember { mutableIntStateOf(0) }
    Writer(c.sign.text[0], guide = false, { gain = m.answer(it.done, it.slips) }, head = {
        Label(Texts.write, 15.sp, bold = true, color = Pink)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Label(c.sign.ask, if (c.sign.ask.length > 5) 28.sp else 40.sp, bold = true)
            if (m.voice.ready) SoundButton { m.voice.say(c.sign.text) }
        }
    }) { end -> if (end != null) Wrote(m, c, end, gain) { Next(m, c, it, if (end.done) Leaf else Pink, if (end.done) LeafDark else PinkDark) } }
}

/** After the writing: the prize; a sign that came out goes on by itself, one that didn't is traced next. */
@Composable
fun Wrote(m: GameModel, c: Card, w: Writing, gain: Int, next: @Composable (String) -> Unit) {
    if (gain > 0) Prize(gain)
    if (w.done) LaunchedEffect(Unit) { delay(if (w.slips == 0) 1500 else 2400); m.next(c) }
    next(if (w.done) Texts.next else Texts.traceIt)
}

@Composable
private fun SignChoice(m: GameModel, c: SignCard.Choice) {
    var picked by remember { mutableStateOf<Sign?>(null) }
    if (!c.toSound) LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    if (LocalRoom.current.height > FACES) Face(Person.GIRL, happy = picked === c.sign, size = 84.dp, back = Color(0xFFFFD9E3))
    Label(if (c.toSound) Texts.howRead else Texts.whichSign, 15.sp, bold = true, color = Pink)
    Label(if (c.toSound) c.sign.text else c.sign.ask, if (c.toSound) 92.sp else 46.sp, bold = !c.toSound)
    for (pair in c.options.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (o in pair) {
            val good = picked != null && o === c.sign
            val bad = picked === o && !good
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper).border(2.dp, if (good) Leaf else if (bad) Red else Color(0xFFF6D3DD), RoundedCornerShape(20.dp))
                    .clickable(enabled = picked == null, role = Role.Button) { if (picked == null) { picked = o; m.answer(o === c.sign); m.voice.say(c.sign.text) } }.padding(10.dp), Alignment.Center,
            ) { Label(if (c.toSound) o.sound else o.text, if (c.toSound) 26.sp else 44.sp, bold = c.toSound) }
        }
    }
    val p = picked ?: return
    if (p === c.sign) LaunchedEffect(Unit) { delay(1000); m.next(c) }
    else {
        Label("${c.sign.text} — ${c.sign.ask},   ${p.text} — ${p.ask}", 18.sp, bold = true, color = Red, align = TextAlign.Center)
        c.sign.hint?.let { Hint(it) }
    }
    Next(m, c, color = if (p === c.sign) Leaf else Pink, dark = if (p === c.sign) LeafDark else PinkDark)
}
