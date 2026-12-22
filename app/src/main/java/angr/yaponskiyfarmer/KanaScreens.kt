package angr.yaponskiyfarmer

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.write.Grade
import angr.yaponskiyfarmer.core.write.Judge
import angr.yaponskiyfarmer.core.write.Shapes
import angr.yaponskiyfarmer.core.write.Verdict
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
    val row = Kana.nextRow(a, s)
    val due = Kana.due(a, s, System.currentTimeMillis()).size
    Candy({ m.startKana(a) }, Modifier.padding(top = 10.dp).widthIn(max = 480.dp).fillMaxWidth(), if (row.isEmpty() && due == 0) Leaf else Pink, if (row.isEmpty() && due == 0) LeafDark else PinkDark) {
        Label(Texts.kanaButton(row.map { it.text }, due), 18.sp, bold = true, color = Color.White, align = TextAlign.Center)
    }
    Column(Modifier.weight(1f).widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((kind, list) in Kana.of(a).groupBy { it.kind }) {
            if (kind != KanaKind.PLAIN) Label(if (kind == KanaKind.VOICED) Texts.voiced else Texts.small, 15.sp, bold = true, color = PinkDark, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            for (r in list.groupBy { it.row }.values) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                // three signs of a row of five stand under their vowels: や, ゆ, よ — а, у, о
                val cells = if (kind == KanaKind.PLAIN && r.size == 3) listOf(r[0], null, r[1], null, r[2]) else r
                for (x in cells) if (x == null) Spacer(Modifier.weight(1f)) else SignCell(m, x, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SignCell(m: GameModel, x: Sign, modifier: Modifier) {
    val level = m.save.signs[x.text]?.level ?: 0
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(if (level == 0) Paper else Leaf.copy(alpha = .14f + .13f * level).let { it.over(Paper) }).clickable(role = Role.Button) { m.openSign(x.text) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(x.text, 26.sp, color = if (level == 0) InkSoft else Ink)
        Label(x.sound, 13.sp, bold = true, color = if (level == 0) InkSoft else LeafDark)
    }
}
private fun Color.over(b: Color) = Color(red * alpha + b.red * (1 - alpha), green * alpha + b.green * (1 - alpha), blue * alpha + b.blue * (1 - alpha))

/** The hint with the sound in bold. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(buildAnnotatedString {
    text.split("**").forEachIndexed { i, t -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Pink)) { append(t) } else append(t) }
}, modifier, color = Ink, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)

/** One sign: how it is written, what it looks like, and a pad to practise as long as one likes. */
@Composable
fun SignScreen(m: GameModel, text: String) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val x = Kana.byText.getValue(text)
    val list = Kana.of(x.alphabet)
    val i = list.indexOf(x)
    Header("$text — ${x.ask}", { m.back() }, m.save.signs[text]?.let { Texts.level(it.level) } ?: Texts.notMet) {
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
                1 -> { var round by remember { mutableIntStateOf(0) }; key(round) { Tracing(x) { again -> Candy({ round++ }, Modifier.fillMaxWidth(), if (again) Leaf else Sky, if (again) LeafDark else SkyDark) { Label(Texts.onceMore, 17.sp, bold = true, color = Color.White) } } } }
                else -> { var round by remember { mutableIntStateOf(0) }; key(round) { FromMemory(x, {}) { v, _ -> if (v != null) Candy({ round++ }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label(Texts.onceMore, 17.sp, bold = true, color = Color.White) } } } }
            }
            x.hint?.let { Hint(it) }
            if (x.kind == KanaKind.VOICED) Hint(Texts.voicedAbout)
        }
    }
}

// ---------------------------------------------------------------- writing

/** Over the grey sign, stroke by stroke; a wrong stroke goes out, after three tries the pad helps. [foot] gets true when all is done. */
@Composable
private fun Tracing(x: Sign, onDone: () -> Unit = {}, foot: @Composable (Boolean) -> Unit) {
    val shape = Shapes.of(x.text[0])!!
    val drawing = remember { Drawing() }
    var passed by remember { mutableIntStateOf(0) }
    var tries by remember { mutableIntStateOf(0) }
    var say by remember { mutableStateOf<String?>(null) }
    val over = passed == shape.strokes.size
    WritePad(drawing, Modifier.widthIn(max = 320.dp).fillMaxWidth(), enabled = !over, model = shape, passed = passed) { s ->
        val wrong = Judge.traced(s, x.text[0], passed)
        if (wrong == null || tries >= 2) { passed++; tries = 0; say = null; if (passed == shape.strokes.size) onDone() } else { tries++; say = Texts.traceRemark(wrong) }
        drawing.clear()
    }
    Label(if (over) Texts.traced else say ?: Texts.strokeOf(passed + 1, shape.strokes.size), 16.sp, bold = true, color = if (over) LeafDark else if (say != null) Red else InkSoft, align = TextAlign.Center)
    foot(over)
}

/** From memory. The check comes by itself soon after the last stroke, or by the button. [foot] gets the verdict (null — still drawing). */
@Composable
private fun FromMemory(x: Sign, onVerdict: (Verdict) -> Unit, foot: @Composable (Verdict?, forgot: Boolean) -> Unit) {
    val shape = Shapes.of(x.text[0])!!
    val drawing = remember { Drawing() }
    var verdict by remember { mutableStateOf<Verdict?>(null) }
    var forgot by remember { mutableStateOf(false) }
    fun check() { if (verdict == null) verdict = Judge.look(drawing.strokes.toList(), x.text[0]).also(onVerdict) }
    val count = drawing.strokes.size
    val busy = drawing.now.isNotEmpty()
    LaunchedEffect(count, busy) { if (!busy && count >= shape.strokes.size && verdict == null) { delay(900); check() } }
    val v = verdict
    if (forgot) StrokeMovie(shape, Modifier.widthIn(max = 320.dp).fillMaxWidth())
    else WritePad(drawing, Modifier.widthIn(max = 320.dp).fillMaxWidth(), enabled = v == null, answer = if (v == null) null else shape, tint = when (v?.grade) { null -> Ink; Grade.WRONG -> Red; else -> Ink })
    if (v == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Candy({ drawing.undo() }, Modifier.weight(1f), Sky, SkyDark, enabled = count > 0) { Label(Texts.undo, 15.sp, bold = true, color = Color.White) }
        if (count == 0) Candy({ forgot = true; check() }, Modifier.weight(1f), Color(0xFFB7A8BF), Color(0xFF94859D)) { Label(Texts.forgot, 15.sp, bold = true, color = Color.White) }
        else Candy({ check() }, Modifier.weight(1f), Leaf, LeafDark) { Label(Texts.check, 15.sp, bold = true, color = Color.White) }
    } else {
        Label(if (forgot) Texts.lookAgain else Texts.grade(v), 19.sp, bold = true, color = when (v.grade) { Grade.FINE -> LeafDark; Grade.FAIR -> GoldDark; Grade.WRONG -> Red }, align = TextAlign.Center)
        if (!forgot) for (r in v.remarks) Label(Texts.remark(r), 15.sp, align = TextAlign.Center)
    }
    foot(v, forgot)
}

// ---------------------------------------------------------------- the round

@Composable
fun KanaRoundScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(16.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val card = m.signCard
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton("×") { m.back() }
        val p by animateFloatAsState(if (card == null) 1f else m.progress)
        Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).clip(CircleShape).background(Leaf)) }
        Pill(Art.kotoIcon, "${m.earned}")
    }
    if (card == null) KanaSummary(m) else key(card) {
        Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            when (card) {
                is SignCard.Meet -> MeetCard(m, card)
                is SignCard.Trace -> TraceCard(m, card)
                is SignCard.Choice -> SignChoice(m, card)
                is SignCard.Write -> WriteCard(m, card)
            }
        }
    }
}

@Composable
private fun Next(m: GameModel, c: SignCard, text: String = Texts.next, color: Color = Pink, dark: Color = PinkDark) = Candy({ m.nextSign(c) }, Modifier.fillMaxWidth(), color, dark) { Label(text, 19.sp, bold = true, color = Color.White) }

@Composable
private fun MeetCard(m: GameModel, c: SignCard.Meet) {
    LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    Label(Texts.newSign, 15.sp, bold = true, color = Pink)
    val shape = if (c.sign.writable) Shapes.of(c.sign.text[0]) else null
    if (shape != null) StrokeMovie(shape, Modifier.widthIn(max = 260.dp).fillMaxWidth()) else Label(c.sign.text, 100.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Label(c.sign.ask, 40.sp, bold = true)
        if (m.voice.ready) SoundButton { m.voice.say(c.sign.text) }
    }
    Hint(c.sign.hint ?: if (c.sign.kind == KanaKind.VOICED) Texts.voicedAbout else Texts.pair(c.sign.text))
    Next(m, c, if (shape != null) Texts.tryIt else Texts.gotIt)
}

@Composable
private fun TraceCard(m: GameModel, c: SignCard.Trace) {
    Label(Texts.trace(c.sign.ask), 20.sp, bold = true, align = TextAlign.Center)
    Tracing(c.sign, { m.voice.say(c.sign.text) }) { over -> if (over) { LaunchedEffect(Unit) { delay(1500); m.nextSign(c) }; Next(m, c, color = Leaf, dark = LeafDark) } }
}

@Composable
private fun WriteCard(m: GameModel, c: SignCard.Write) {
    LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    Label(Texts.write, 15.sp, bold = true, color = Pink)
    Label(c.sign.ask, 40.sp, bold = true)
    FromMemory(c.sign, { v -> m.answerSign(v.right) }) { v, _ ->
        if (v != null) {
            if (v.grade == Grade.FINE) LaunchedEffect(Unit) { delay(1500); m.nextSign(c) }
            Next(m, c, color = if (v.right) Leaf else Pink, dark = if (v.right) LeafDark else PinkDark)
        }
    }
}

@Composable
private fun SignChoice(m: GameModel, c: SignCard.Choice) {
    var picked by remember { mutableStateOf<Sign?>(null) }
    if (!c.toSound) LaunchedEffect(Unit) { m.voice.say(c.sign.text) }
    Face(Person.GIRL, happy = picked === c.sign, size = 84.dp, back = Color(0xFFFFD9E3))
    Label(if (c.toSound) Texts.howRead else Texts.whichSign, 15.sp, bold = true, color = Pink)
    Label(if (c.toSound) c.sign.text else c.sign.ask, if (c.toSound) 92.sp else 46.sp, bold = !c.toSound)
    for (pair in c.options.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (o in pair) {
            val good = picked != null && o === c.sign
            val bad = picked === o && !good
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper).border(2.dp, if (good) Leaf else if (bad) Red else Color(0xFFF6D3DD), RoundedCornerShape(20.dp))
                    .clickable(enabled = picked == null, role = Role.Button) { if (picked == null) { picked = o; m.answerSign(o === c.sign); m.voice.say(c.sign.text) } }.padding(10.dp), Alignment.Center,
            ) { Label(if (c.toSound) o.sound else o.text, if (c.toSound) 26.sp else 44.sp, bold = c.toSound) }
        }
    }
    val p = picked ?: return
    if (p === c.sign) LaunchedEffect(Unit) { delay(1000); m.nextSign(c) }
    else {
        Label("${c.sign.text} — ${c.sign.ask},   ${p.text} — ${p.ask}", 18.sp, bold = true, color = Red, align = TextAlign.Center)
        c.sign.hint?.let { Hint(it) }
    }
    Next(m, c, color = if (p === c.sign) Leaf else Pink, dark = if (p === c.sign) LeafDark else PinkDark)
}

@Composable
private fun ColumnScope.KanaSummary(m: GameModel) = Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
    Face(Person.GRANNY, happy = true, size = 120.dp, back = Color(0xFFEDE4F5))
    Label(Texts.roundOver, 24.sp, bold = true)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Art.kotoIcon, 34.dp); Label("+${Texts.koto(m.earned)}", 22.sp, bold = true, color = Pink) }
    if (m.newSigns.isNotEmpty()) {
        Label(Texts.nowYouKnow, 16.sp, color = InkSoft)
        Label(m.newSigns.sortedBy { Kana.all.indexOf(it) }.joinToString("  ") { it.text }, 40.sp, align = TextAlign.Center)
        val words = remember { Words.n5.filter { w -> Kana.readable(w.kana, m.save) && w.kana.length > 1 && m.newSigns.any { it.text in w.kana } }.take(4) }
        if (words.isNotEmpty()) { Label(Texts.canRead, 16.sp, color = InkSoft); for (w in words) Label("${w.kana} — ${w.kiriji}, ${w.ru}", 17.sp, align = TextAlign.Center) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.startKana(m.alphabet) }, Modifier.weight(1f), Sky, SkyDark) { Label(Texts.again, 17.sp, bold = true, color = Color.White) }
        Candy({ m.home() }, Modifier.weight(1f)) { Label(Texts.toFarm, 17.sp, bold = true, color = Color.White) }
    }
}
