package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Cat
import angr.yaponskiyfarmer.core.art.LibraryRoom
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.read.*
import angr.yaponskiyfarmer.core.school.Mood

private val Parchment = Color(0xFFFFF8EC)
private val Marked = Color(0xFFFFE49B)

private val covers = listOf(Color(0xFFD9656B), Color(0xFF5C93BD), Color(0xFF6FA96B), Color(0xFFE9A64B), Color(0xFF9A7FBE))

/** The library: one comes here to read for oneself. The cat at the counter offers a story; any other may be taken as well. */
@Composable
fun LibraryScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(Parchment).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Header(Texts.library, { m.back() }, Texts.booksRead(m.save.read.size, Stories.all.size)) { RoundButton("?") { m.openHelp("reader") } }
    val next = remember(m.save.read) { Stories.next(m.save.read) }
    Column(Modifier.weight(1f).widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Counter(m)
        for ((i, s) in Stories.all.withIndex()) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp)).background(Color.White).clickable(role = Role.Button) { m.openBook(s.id) }) {
            Box(Modifier.width(16.dp).fillMaxHeight().background(covers[i % covers.size]))
            Column(Modifier.padding(16.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (s === next) Label(Texts.catAdvises, 13.sp, bold = true, color = Color.White, modifier = Modifier.clip(CircleShape).background(Gold).padding(11.dp, 4.dp))
                Label(s.titleRu, 20.sp, bold = true)
                Label("${Ja.line(s.title, Script.KIRIJI)} · ${Ja.line(s.title, Script.KANJI)}", 14.sp, color = Pink, bold = true)
                Label(s.about, 15.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val part = s.known(m.save.words.keys)
                    Box(Modifier.width(90.dp).height(8.dp).clip(CircleShape).background(Grey)) { Box(Modifier.fillMaxHeight().fillMaxWidth(part).background(Leaf)) }
                    Label(Texts.knownPart(part), 13.sp, color = InkSoft, modifier = Modifier.weight(1f))
                    if (s.id in m.save.read) Label("✓ ${Texts.readDone}", 13.sp, bold = true, color = LeafDark)
                }
            }
        }
    }
}

/** The shelves, the counter and the cat. Stroke him, and he says something else. */
@Composable
private fun Counter(m: GameModel) = BoxWithConstraints(Modifier.fillMaxWidth().height(176.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)).clip(RoundedCornerShape(24.dp))) {   // large letters need a taller room
    var strokes by rememberSaveable { mutableIntStateOf(0) }
    val room = remember(maxWidth, maxHeight) { LibraryRoom(maxWidth.value, maxHeight.value) }
    val lines = Texts.cat(m.save)
    Canvas(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { strokes++ }) {
        val k = size.width / room.w
        sprite(room.back, 0f, 0f, k)
        sprite(Cat.portrait(if (strokes == 0) Mood.CALM else if (strokes % 3 == 2) Mood.WONDER else Mood.HAPPY), room.catX * k, room.catY * k, k * room.scale)
        sprite(room.front, 0f, 0f, k)
        val y = room.mouth * k; val x = room.bubble * k
        drawPath(Path().apply { moveTo(x + 2, y - 9 * k); lineTo(x - 11 * k, y + 2 * k); lineTo(x + 2, y + 9 * k); close() }, Paper)
    }
    // the words stand level with his mouth
    Column(Modifier.padding(start = room.bubble.dp, end = 12.dp, top = 10.dp).fillMaxWidth().heightIn(min = (room.mouth + 8).dp).clip(RoundedCornerShape(18.dp)).background(Paper).padding(13.dp, 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(Texts.catName, 13.sp, bold = true, color = Pink)
        Label(lines[strokes % lines.size], 14.sp)
    }
}

/** The marks go with the word they belong to: an opening quote — with the next one, the rest — with the one before. */
private fun pieces(tokens: List<Token>): List<List<Token>> {
    val out = ArrayList<MutableList<Token>>()
    var glue = false
    for (t in tokens) {
        val opens = t.ja.text == "「"
        if (glue || (t.ja.isMark && !opens && out.isNotEmpty())) out.last() += t else out += mutableListOf(t)
        glue = opens
    }
    return out
}

@Composable
fun StoryScreen(m: GameModel, id: String) = Column(Modifier.fillMaxSize().background(Parchment).safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
    val story = remember(id) { Stories.of(id) }
    var picked by remember { mutableStateOf<Pair<Sentence, Token>?>(null) }
    var russian by remember { mutableStateOf(false) }
    val script = m.script
    Box(Modifier.padding(16.dp, 10.dp)) { Header(story.titleRu, { m.back() }) { ScriptSwitch(script) { m.setScript(it) } } }
    Column(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Label(Ja.line(story.title, script), 24.sp, bold = true, color = PinkDark)
        for (paragraph in story.paragraphs) Paragraph(m, paragraph, script, picked) { s, t ->
            picked = if (picked?.second === t) null else { m.voice.say(t.ja.text); s to t }
        }
        Quiz(m, story)
    }
    val p = picked
    if (p == null) Label(Texts.tapWord, 13.sp, color = InkSoft, modifier = Modifier.padding(10.dp)) else WordPanel(m, p.first, p.second, russian) { russian = !russian }
}

@Composable
private fun ScriptSwitch(now: Script, pick: (Script) -> Unit) = Row(Modifier.clip(CircleShape).background(PinkSoft)) {
    for ((s, name) in listOf(Script.KIRIJI to "аб", Script.KANA to "あ", Script.KANJI to "漢"))
        Box(Modifier.size(44.dp, 40.dp).clip(CircleShape).background(if (s == now) Pink else Color.Transparent).clickable(role = Role.Button) { pick(s) }, Alignment.Center) { Label(name, 17.sp, bold = true, color = if (s == now) Color.White else InkSoft) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Paragraph(m: GameModel, sentences: List<Sentence>, script: Script, picked: Pair<Sentence, Token>?, onPick: (Sentence, Token) -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(if (script == Script.KIRIJI) 4.dp else 1.dp), verticalArrangement = Arrangement.spacedBy(if (script == Script.KANJI) 4.dp else 8.dp),
) {
    for (s in sentences) for (piece in remember(s) { pieces(s.tokens) }) Row(verticalAlignment = Alignment.Bottom) {
        for (t in piece) if (t.ja.isMark) Label(t.ja.show(script), 22.sp, modifier = Modifier.padding(vertical = 3.dp)) else {
            val word = t.word
            val line = when { word == null -> null; word.id in m.save.words -> Leaf; word.id in m.save.wanted -> Pink; else -> null }
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(if (picked?.second === t) Marked else if (picked?.first === s) Color(0x33FFD36B) else Color.Transparent)
                    .clickable(role = Role.Button) { onPick(s, t) }.padding(horizontal = 3.dp, vertical = 3.dp)
                    .drawBehind { if (line != null) drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(), StrokeCap.Round) },
            ) { if (script == Script.KANJI) Ruby(t.ja) else Label(t.ja.show(script), 22.sp) }
        }
    }
}

/** Kanji with the kana over them. */
@Composable
private fun Ruby(w: JaWord) = Row(verticalAlignment = Alignment.Bottom) {
    for ((text, ruby) in w.parts) Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Label(ruby ?: "", 10.sp, color = InkSoft)
        Label(text, 23.sp)
    }
}

/** What the word means here, where it comes from, what the sentence says. */
@Composable
private fun WordPanel(m: GameModel, s: Sentence, t: Token, russian: Boolean, toggle: () -> Unit) = Column(
    Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color.White).heightIn(max = 330.dp).verticalScroll(rememberScrollState()).padding(18.dp, 14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val w = t.word
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Label(t.ja.kiriji, 25.sp, bold = true)
            Label(if (t.ja.text == t.ja.kana) t.ja.kana else "${t.ja.kana} · ${t.ja.text}", 14.sp, color = InkSoft)
        }
        if (m.voice.ready) SoundButton { m.voice.say(t.ja.text) }
    }
    (t.gloss ?: t.particle?.gloss)?.let { Label(it.replaceFirstChar { c -> c.uppercase() }, 19.sp, bold = true, color = PinkDark) }
    if (w != null && (w.kana != t.ja.kana || w.ru != t.gloss)) Label("${w.kiriji} — ${w.ru}", 15.sp)
    val note = t.form?.label ?: if (t.gloss != null) t.particle?.gloss else null
    val article = t.form?.article ?: t.particle?.article
    if (article != null) Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFE3F1F8)).clickable(role = Role.Button) { m.openHelp(article) }.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (note != null) Label(note.replaceFirstChar { it.uppercase() }, 14.sp, modifier = Modifier.weight(1f, fill = false))
        Label("${Texts.grammar} ›", 14.sp, bold = true, color = SkyDark)
    }
    if (w != null) {
        val level = m.save.words[w.id]?.level
        when {
            level != null -> Label("✓ ${Texts.level(level)}", 14.sp, bold = true, color = LeafDark)
            w.id in m.save.wanted -> Label("✓ ${Texts.willCome}", 14.sp, bold = true, color = Pink, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { m.forget(w) }.padding(vertical = 4.dp))
            else -> Candy({ m.remember(w) }, Modifier.fillMaxWidth()) { Label(Texts.remember, 16.sp, bold = true, color = Color.White) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Label(if (russian) Texts.hide else Texts.sentence, 14.sp, bold = true, color = SkyDark, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = toggle).padding(vertical = 6.dp))
        if (m.voice.ready) Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFE3F1F8)).clickable(role = Role.Button) { m.voice.say(s.say) }, Alignment.Center) { Icon(Art.soundIcon, 20.dp) }
    }
    if (russian) Label(s.ru, 16.sp)
}

/** Three questions, as in the exam's reading part. The answers pay once. */
@Composable
private fun Quiz(m: GameModel, story: Story) {
    val answers = remember(story) { story.questions.map { it.answers.shuffled() } }
    val picked = remember(story) { mutableStateMapOf<Int, String>() }
    var gain by remember(story) { mutableStateOf<Int?>(null) }
    val right = story.questions.indices.count { picked[it] == story.questions[it].right }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(PinkSoft).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Face(Person.GIRL, happy = gain != null, size = 56.dp, back = Color(0xFFFFD9E3))
            Label(Texts.questions, 20.sp, bold = true)
        }
        story.questions.forEachIndexed { i, q ->
            Label(q.ask, 17.sp, bold = true)
            for (a in answers[i]) {
                val done = picked[i] != null
                val good = done && a == q.right
                val bad = picked[i] == a && !good
                Label(a, 16.sp, align = TextAlign.Start, color = if (done && !good && !bad) InkSoft else Ink, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper)
                    .border(2.dp, if (good) Leaf else if (bad) Red else Color.Transparent, RoundedCornerShape(16.dp))
                    .clickable(enabled = !done, role = Role.Button) {
                        if (picked[i] == null) {
                            picked[i] = a
                            if (picked.size == story.questions.size) gain = m.finishStory(story.id, story.questions.indices.count { picked[it] == story.questions[it].right })
                        }
                    }.padding(14.dp, 11.dp))
            }
        }
        gain?.let { Label(Texts.storyResult(right, story.questions.size, it), 18.sp, bold = true, color = LeafDark) }
    }
}
