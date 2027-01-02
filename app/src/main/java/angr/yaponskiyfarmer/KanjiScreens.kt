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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.JaWord
import angr.yaponskiyfarmer.core.school.Lessons
import angr.yaponskiyfarmer.core.write.Shapes
import kotlinx.coroutines.delay

val Violet = Color(0xFF9B7FC4)
private val VioletDark = Color(0xFF7A60A3)
private val VioletSoft = Color(0xFFF3EDFA)
private val Edge = Color(0xFFE0D3F0)

/** Kanji with the kana over them; [bare] — over which signs it isn't needed any more, [mark] — the sign to show in colour. */
@Composable
fun Ruby(w: JaWord, size: TextUnit = 23.sp, mark: Char? = null, bare: (String) -> Boolean = { false }) = Row(verticalAlignment = Alignment.Bottom) {
    for ((text, ruby) in w.parts) Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Label(if (ruby == null || bare(text)) "" else ruby, (size.value * .44f).coerceAtLeast(10f).sp, color = InkSoft)
        Label(text, size, color = if (mark != null && mark in text) Violet else Ink)
    }
}

/** All the kanji of N5, step by step: what is known, what opens next. */
@Composable
fun KanjiScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(VioletSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val s = m.save
    Header(Texts.strand(Strand.KANJI), { m.back() }, Texts.known(s.kanji.size, Glyphs.all.size)) { RoundButton("?") { m.openHelp("kanji") } }
    val task = remember(s) { m.task(Strand.KANJI) }
    val lesson = if (task == null) remember(s) { Ways.of(s).lesson(Course.items(Strand.KANJI, s)) }?.let { Lessons.byId.getValue(it.key) } else null
    if (lesson != null) Candy({ if (lesson.open(s)) m.openLesson(lesson.id) else m.openSchool() }, Modifier.padding(top = 10.dp).widthIn(max = 480.dp).fillMaxWidth(), Gold, GoldDark) { Label(Texts.lessonFirst(lesson), 17.sp, bold = true, color = Color.White, align = TextAlign.Center) }
    else if (task != null) Candy({ m.study(task) }, Modifier.padding(top = 10.dp).widthIn(max = 480.dp).fillMaxWidth(), Violet, VioletDark) { Label(Texts.task(task), 18.sp, bold = true, color = Color.White, align = TextAlign.Center) }
    else Label(Texts.waits(Strand.KANJI, s), 15.sp, color = InkSoft, align = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
    Column(Modifier.weight(1f).widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (step in Glyphs.steps) {
            val gate = Gates.shut(step.list[0], s)
            Row(Modifier.padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(step.title, 16.sp, bold = true, color = VioletDark)
                Label(if (gate == null) "${step.list.count { it.text in s.kanji }} из ${step.list.size}" else Texts.lessonFirst(gate), 13.sp, color = InkSoft)
            }
            for (row in step.list.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (g in row) GlyphCell(m, g, Modifier.weight(1f))
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun GlyphCell(m: GameModel, g: Glyph, modifier: Modifier) {
    val level = m.save.kanji[g.text]?.level ?: 0
    val open = level > 0 || Gates.shut(g, m.save) == null   // its lesson goes first
    Column(modifier.alpha(if (open) 1f else .45f).clip(RoundedCornerShape(14.dp)).background(if (level == 0) Paper else Violet.copy(alpha = .1f + .08f * level).over(Paper)).clickable(enabled = open, role = Role.Button) { m.openGlyph(g.text) }.padding(3.dp, 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(g.text, 30.sp, color = if (level == 0) InkSoft else Ink)
        Label(g.short, 12.sp, bold = level > 0, color = if (level == 0) InkSoft else VioletDark, align = TextAlign.Center)
    }
}

/** The readings: Japanese, then Chinese. */
@Composable
private fun ReadingsLine(g: Glyph) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    for ((name, list) in listOf(Texts.kun to g.info.kun, Texts.on to g.info.on)) if (list.isNotEmpty())
        Label("$name: " + list.joinToString(", ") { "${Kana.hira(it).replace(".", "·")} ${g.info.kiriji(it)}" }, 15.sp, color = InkSoft, align = TextAlign.Center)
}

/** Words with the sign, each can be heard. */
@Composable
private fun WordRows(m: GameModel, g: Glyph, words: List<GlyphWord>) {
    for (w in words) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper).clickable(enabled = m.voice.ready, role = Role.Button) { m.voice.say(w.kana) }.padding(14.dp, 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Ruby(w.ja, 25.sp, mark = g.sign)
        Column(Modifier.weight(1f)) { Label(w.ja.kiriji, 15.sp, bold = true); Label(w.ru, 14.sp, color = InkSoft) }
        if (m.voice.ready) Icon(Art.soundIcon, 22.dp)
    }
}

/** One kanji: how it is written, what it looks like, how it is read, its words — and a pad to practise. */
@Composable
fun GlyphScreen(m: GameModel, text: String) = Column(Modifier.fillMaxSize().background(VioletSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val g = Glyphs.byText.getValue(text)
    val list = Glyphs.all.filter { it.text == text || it.text in m.save.kanji || Gates.shut(it, m.save) == null }
    val i = list.indexOf(g)
    Header("$text — ${g.short}", { m.back() }, m.save.kanji[text]?.let { Texts.signLevel(it.level) } ?: Texts.notMet) {
        list.getOrNull(i - 1)?.let { b -> RoundButton("‹") { m.turnGlyph(b.text) } }
        list.getOrNull(i + 1)?.let { b -> RoundButton("›") { m.turnGlyph(b.text) } }
    }
    Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        var way by remember { mutableIntStateOf(0) }   // look, over the model, from memory
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(Paper)) {
            Texts.ways.forEachIndexed { n, name -> Box(Modifier.weight(1f).clip(CircleShape).background(if (n == way) Violet else Color.Transparent).clickable(role = Role.Button) { way = n }.padding(9.dp), Alignment.Center) { Label(name, 14.sp, bold = true, color = if (n == way) Color.White else InkSoft) } }
        }
        if (way == 0) StrokeMovie(Shapes.of(g.sign)!!, Modifier.widthIn(max = 280.dp).fillMaxWidth())
        else { var round by remember(way) { mutableIntStateOf(0) }; key(way, round) { Writer(g.sign, guide = way == 1) { end -> if (end != null) Candy({ round++ }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label(Texts.onceMore, 17.sp, bold = true, color = Color.White) } } } }
        Label(g.ru, 24.sp, bold = true, align = TextAlign.Center)
        Hint(g.hint)
        // two readings of one sign have to be explained first
        val both = Glyphs.both(m.save)
        if (both) ReadingsLine(g)
        // its own words, then those it is met in later — once all their signs are known
        WordRows(m, g, (Glyphs.examples(g, m.save) + Glyphs.readable(g, both) { it in m.save.kanji }).distinct())
    }
}

// ---------------------------------------------------------------- the round

@Composable
fun GlyphCardView(m: GameModel, card: GlyphCard) = when (card) {
    is GlyphCard.Meet -> MeetGlyph(m, card)
    is GlyphCard.Trace -> TraceGlyph(m, card)
    is GlyphCard.Meaning -> MeaningCard(m, card)
    is GlyphCard.Read -> ReadCard(m, card)
    is GlyphCard.Spell -> SpellCard(m, card)
    is GlyphCard.Write -> WriteGlyph(m, card)
}

@Composable
private fun Next(m: GameModel, c: GlyphCard, right: Boolean, text: String = Texts.next) = Candy({ m.next(c) }, Modifier.fillMaxWidth(), if (right) Leaf else Violet, if (right) LeafDark else VioletDark) { Label(text, 19.sp, bold = true, color = Color.White) }

@Composable
private fun MeetGlyph(m: GameModel, c: GlyphCard.Meet) {
    val g = c.glyph
    LaunchedEffect(Unit) { m.voice.say(g.examples[0].kana) }
    Label(Texts.newGlyph, 15.sp, bold = true, color = Violet)
    StrokeMovie(Shapes.of(g.sign)!!, Modifier.widthIn(max = (LocalRoom.current.height - 430.dp).coerceIn(140.dp, 230.dp)).fillMaxWidth())
    Label(g.ru, 28.sp, bold = true, align = TextAlign.Center)
    Hint(g.hint)
    WordRows(m, g, Glyphs.examples(g, m.save))
    Next(m, c, false, Texts.traceIt)
}

@Composable
private fun TraceGlyph(m: GameModel, c: GlyphCard.Trace) {
    Writer(c.glyph.sign, guide = true, around = 230.dp, head = { Label(Texts.trace(c.glyph.short), 20.sp, bold = true, align = TextAlign.Center) }) { end -> if (end != null) { LaunchedEffect(Unit) { delay(1200); m.next(c) }; Next(m, c, true) } }
}

/** The word with the sign's place told by sound: でん車. */
@Composable
private fun WriteGlyph(m: GameModel, c: GlyphCard.Write) {
    LaunchedEffect(Unit) { m.voice.say(c.word.kana) }
    var gain by remember { mutableIntStateOf(0) }
    Writer(c.glyph.sign, guide = false, { gain = m.answer(it.done, it.slips) }, 375.dp, {
        Label(Texts.write, 15.sp, bold = true, color = Violet)
        Label(c.glyph.short, 30.sp, bold = true, align = TextAlign.Center)
        Row(verticalAlignment = Alignment.Bottom) { for ((text, ruby) in c.word.ja.parts) if (c.glyph.sign in text) Label(ruby!!, 24.sp, bold = true, color = Violet) else Label(text, 24.sp) }
        Label(c.word.ru, 15.sp, color = InkSoft, align = TextAlign.Center)
    }) { end -> if (end != null) Wrote(m, c, end, gain) { Next(m, c, end.done, it) } }
}

@Composable
private fun MeaningCard(m: GameModel, c: GlyphCard.Meaning) = Question(m, c, c.options, c.glyph, if (c.toMeaning) Texts.whatMeans else Texts.whichGlyph, if (c.toMeaning) null else c.glyph.examples[0].kana,
    { if (c.toMeaning) Label(c.glyph.text, 96.sp) else Label(c.glyph.ru, 30.sp, bold = true, align = TextAlign.Center) },
    { o -> if (c.toMeaning) Label(o.ru, 16.sp, bold = true, align = TextAlign.Center) else Label(o.text, 46.sp) },
) { p -> if (p !== c.glyph) { Label("${c.glyph.text} — ${c.glyph.ru},   ${p.text} — ${p.ru}", 17.sp, bold = true, color = Red, align = TextAlign.Center); Hint(c.glyph.hint) } }

@Composable
private fun ReadCard(m: GameModel, c: GlyphCard.Read) = Question(m, c, c.options, c.word.kana, Texts.howRead, null,
    { Label(c.word.text, if (c.word.text.length > 3) 48.sp else 64.sp); if (c.word.bare) Label(c.word.ru, 17.sp, color = InkSoft, align = TextAlign.Center) },
    { o -> Label(o, 23.sp, bold = true); if (!Kana.readable(o, m.save)) Label(Kiriji.of(o), 13.sp, color = InkSoft) },
    { m.voice.say(c.word.kana) },
) { WordRows(m, c.glyph, listOf(c.word)) }

@Composable
private fun SpellCard(m: GameModel, c: GlyphCard.Spell) = Question(m, c, c.options, c.glyph, Texts.howWritten, c.word.kana,
    { Label(c.word.kana, 38.sp, bold = true); Label(c.word.ru, 17.sp, color = InkSoft, align = TextAlign.Center) },
    { o -> Label(c.with(o), if (c.word.text.length > 3) 28.sp else 36.sp) },
) { p -> if (p !== c.glyph) { Label("${c.glyph.text} — ${c.glyph.ru},   ${p.text} — ${p.ru}", 17.sp, bold = true, color = Red, align = TextAlign.Center); Hint(c.glyph.hint) } }

/** Four answers. A right one goes on by itself, a wrong one waits: there is something to read ([after]). [say] is heard at once, [then] — after the answer. */
@Composable
private fun <T> Question(m: GameModel, c: GlyphCard, options: List<T>, right: T, ask: String, say: String?, big: @Composable ColumnScope.() -> Unit, option: @Composable ColumnScope.(T) -> Unit, then: () -> Unit = {}, after: @Composable ColumnScope.(T) -> Unit) {
    var picked by remember { mutableStateOf<Int?>(null) }
    if (say != null) LaunchedEffect(Unit) { m.voice.say(say) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (LocalRoom.current.height > FACES) Face(Person.GIRL, happy = picked != null && options[picked!!] == right, size = 76.dp, back = Color(0xFFE6DAF3))
        Label(ask, 15.sp, bold = true, color = Violet)
        big()
        options.indices.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (n in pair) {
                    val good = picked != null && options[n] == right
                    val bad = picked == n && !good
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper).border(2.dp, if (good) Leaf else if (bad) Red else Edge, RoundedCornerShape(20.dp))
                            .clickable(enabled = picked == null, role = Role.Button) { if (picked == null) { picked = n; m.answer(options[n] == right); then() } }.padding(8.dp, 11.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) { option(options[n]) }
                }
            }
        }
        picked?.let { p ->
            val ok = options[p] == right
            if (ok) LaunchedEffect(Unit) { delay(if (c is GlyphCard.Read) 1700 else 1000); m.next(c) }
            after(options[p])
            Next(m, c, ok)
        }
    }
}

/** Its reading isn't written over it any more: it is learnt. */
fun firm(text: String, m: GameModel) = text.all { (m.save.kanji["$it"]?.level ?: 0) >= Balance.LEARNT }
