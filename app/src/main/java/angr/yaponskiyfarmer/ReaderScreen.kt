package angr.yaponskiyfarmer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.read.*

private val Parchment = Color(0xFFFFF8EC)
private val Marked = Color(0xFFFFE49B)

/** The shelf. */
@Composable
fun BooksScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Header(Texts.books, { m.back() }) { RoundButton("?") { m.openHelp("reader") } }
    Column(Modifier.weight(1f).widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Label(Texts.booksAbout, 15.sp, color = InkSoft)
        for (s in Stories.all) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Parchment).clickable(role = Role.Button) { m.openBook(s.id) }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
