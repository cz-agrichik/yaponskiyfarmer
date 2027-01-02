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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.read.JaWord
import angr.yaponskiyfarmer.core.read.Token
import angr.yaponskiyfarmer.core.school.Lessons
import kotlinx.coroutines.delay

/** The room a card has, without the bar over it. [wide] — the screen lies: what is asked stands on the left, what is answered — on the right. */
class Room(val height: Dp, val wide: Boolean)
val LocalRoom = staticCompositionLocalOf { Room(900.dp, false) }

/** A round: cards about signs, words, kanji and sentences, one after another in any order. Each kind draws itself; here are the frame, the words and the sentences. */
@Composable
fun LearnScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(16.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val card = m.card
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton("×") { m.back() }
        val p by animateFloatAsState(if (card == null) 1f else m.progress)
        Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).clip(CircleShape).background(Leaf)) }
        Pill(Art.kotoIcon, "${m.earned}")
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val room = remember(maxWidth, maxHeight) { Room(maxHeight, maxWidth > maxHeight && maxWidth >= 560.dp) }
        CompositionLocalProvider(LocalRoom provides room) {
            if (card == null) m.round?.let { Summary(m, it) } else key(card) {
                when (card) {
                    is WordCard.Intro -> IntroCard(m, card)
                    is WordCard.Choice -> ChoiceCard(m, card)
                    is WordCard.Build -> BuildCard(m, card)
                    is PhraseCard.Show -> ShowPhrase(m, card)
                    is PhraseCard.Meaning -> PhraseMeaning(m, card)
                    is PhraseCard.Build -> PhraseBuild(m, card)
                    is SignCard, is GlyphCard -> Column(Modifier.align(Alignment.Center).widthIn(max = if (room.wide) 860.dp else 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (card is SignCard) SignCardView(m, card) else if (card is GlyphCard) GlyphCardView(m, card)
                    }
                }
            }
        }
    }
}

/**
 * A card: what is asked ([head]), what is answered ([body]), and what is pinned to the bottom. On a screen that stands they go one under another,
 * on one that lies — side by side; with no [body] everything is in the middle.
 */
@Composable
private fun Page(bottom: @Composable () -> Unit, face: (@Composable () -> Unit)? = null, body: (@Composable ColumnScope.() -> Unit)? = null, head: @Composable ColumnScope.() -> Unit) {
    if (body != null && LocalRoom.current.wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Fitted({}, face, Modifier.weight(1f), content = head)
        Fitted(bottom, null, Modifier.weight(1f), content = body)
    } else Fitted(bottom, face) { head(); body?.invoke(this) }
}

/**
 * The [content] whole on the screen, if there is any way to it. The place for the verdict is kept empty beforehand, so that nothing jumps after the answer —
 * but only as far as nothing has to go for it; the [face] takes what is left over, smaller or none at all. Only what is higher than the screen itself scrolls.
 */
@Composable
private fun Fitted(bottom: @Composable () -> Unit, face: (@Composable () -> Unit)?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Layout(
    content = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        Box(contentAlignment = Alignment.BottomCenter) { bottom() }
        if (face != null) Box { face() }
    },
    modifier = modifier.fillMaxSize(),
) { parts, c ->
    val w = minOf(c.maxWidth, 480.dp.roundToPx()); val h = c.maxHeight; val gap = 12.dp.roundToPx()
    val want = parts[0].maxIntrinsicHeight(w)
    val foot = parts[1].measure(Constraints(minWidth = w, maxWidth = w, maxHeight = h))
    val kept = maxOf(foot.height, minOf(118.dp.roundToPx(), h - want - 2 * gap)).coerceIn(0, h)
    val side = minOf(104.dp.roundToPx(), h - kept - want - 3 * gap)
    val pic = if (parts.size > 2 && side >= 56.dp.roundToPx()) parts[2].measure(Constraints.fixed(side, side)) else null
    val over = if (pic == null) 0 else pic.height + gap
    val text = parts[0].measure(Constraints(minWidth = w, maxWidth = w, maxHeight = (h - kept - over).coerceAtLeast(0)))
    val x = (c.maxWidth - w) / 2; val y = ((h - kept - over - text.height) / 2).coerceAtLeast(0)
    layout(c.maxWidth, h) {
        pic?.place((c.maxWidth - pic.width) / 2, y)
        text.place(x, y + over)
        foot.place(x, h - foot.height)
    }
}

@Composable
private fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Paper).padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content,
)

// ---------------------------------------------------------------- words

@Composable
private fun IntroCard(m: GameModel, c: WordCard.Intro) {
    LaunchedEffect(Unit) { m.voice.say(c.word.say) }
    Page({ Candy({ m.next(c) }, Modifier.fillMaxWidth()) { Label(Texts.gotIt, 19.sp, bold = true, color = Color.White) } }, { Face(Person.GRANNY, happy = true, size = 104.dp, back = Color(0xFFEDE4F5)) }) {
        Sheet {
            Label(Texts.newWord, 15.sp, color = Pink, bold = true)
            Written(m, c.word)
            Label(c.word.ru, 22.sp, align = TextAlign.Center)
            if (m.voice.ready) SoundButton { m.voice.say(c.word.say) }
            for (n in Kiriji.notes(c.word.kiriji)) Label(Texts.note(n), 14.sp, color = InkSoft, align = TextAlign.Center)
        }
    }
}

/** Four answers, two in a row, so that all of them are seen at once. [lines] — whole sentences: one under another. */
@Composable
private fun <T> Answers(options: List<T>, right: T, picked: T?, text: (T) -> String, under: (T) -> String? = { null }, lines: Boolean = false, onPick: (T) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    for (row in options.chunked(if (lines) 1 else 2)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        for (o in row) {
            val good = picked != null && o === right
            val bad = picked === o && !good
            val color = if (picked != null && !good && !bad) InkSoft else Ink
            val t = text(o); val u = under(o)
            Column(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp).clip(RoundedCornerShape(20.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper)
                    .border(2.dp, if (good) Leaf else if (bad) Red else Color(0xFFF6D3DD), RoundedCornerShape(20.dp))
                    .clickable(enabled = picked == null, role = Role.Button) { if (picked == null) onPick(o) }.padding(10.dp, if (u == null) 11.dp else 7.dp),   // two quick taps — one answer
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                val size = when { lines -> if (t.length > 26) 17.sp else 19.sp; u != null -> if (t.length > 7) 18.sp else if (t.length > 5) 21.sp else 24.sp; else -> if (t.length > 20) 15.sp else if (t.length > 11) 17.sp else 20.sp }
                Label(t, size, bold = u == null, align = TextAlign.Center, color = color)
                u?.let { Label(it, 14.sp, bold = true, align = TextAlign.Center, color = InkSoft) }
            }
        }
    }
}

@Composable
private fun ChoiceCard(m: GameModel, c: WordCard.Choice) {
    var picked by remember { mutableStateOf<Word?>(null) }
    if (c.toRussian) LaunchedEffect(Unit) { m.voice.say(c.word.say) }
    val right = picked?.let { it === c.word }
    Page({ Verdict(m, c, right, full(c.word), c.word.ru) }, { Asker(right) }, {
        Answers(c.options, c.word, picked, { if (c.toRussian) it.ru else it.kana }, { if (c.toRussian) null else it.kiriji }) { picked = it; m.answer(it === c.word); m.voice.say(c.word.say) }
    }) { Question(m, c.word, if (c.toRussian) Texts.whatMeans else Texts.howSay, c.toRussian, right) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildCard(m: GameModel, c: WordCard.Build) {
    var taken by remember { mutableStateOf<List<Int>>(emptyList()) }
    var right by remember { mutableStateOf<Boolean?>(null) }
    val need = c.word.letters.size
    Page({ Verdict(m, c, right, full(c.word), c.word.ru) }, { Asker(right) }, {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (n in 0 until need) {
                val i = taken.getOrNull(n)
                Tile(i?.let { c.tiles[it] } ?: "", when { right == true -> LeafSoft; right == false -> RedSoft; i == null -> Color(0xFFFBDDE5); else -> Paper }) {
                    if (right == null && i != null) taken = taken - i
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            c.tiles.forEachIndexed { i, t ->
                if (i in taken) Tile("", Color.Transparent) {} else Tile(t, Color.White) {
                    if (right == null && taken.size < need) {
                        taken = taken + i
                        if (taken.size == need) {
                            val ok = taken.joinToString("") { c.tiles[it] } == c.word.kana
                            right = ok
                            m.answer(ok)
                            m.voice.say(c.word.say)
                        }
                    }
                }
            }
        }
    }) { Question(m, c.word, Texts.buildIt, false, right) }
}

/** Five in a row on a narrow phone. */
@Composable
private fun Tile(text: String, back: Color, onClick: () -> Unit) = Box(
    Modifier.width(60.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(17.dp)).background(back).clickable(enabled = text.isNotEmpty(), role = Role.Button, onClick = onClick), Alignment.Center,
) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Label(text, 26.sp); if (text.isNotEmpty()) Label(Texts.letter(text), 13.sp, bold = true, color = InkSoft) } }

/** The word as it is written, the kiriji under it. In kanji, too, — as soon as they are learnt. */
@Composable
private fun Written(m: GameModel, w: Word) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Label(w.kana, if (w.kana.length > 8) 28.sp else if (w.kana.length > 5) 36.sp else 48.sp, align = TextAlign.Center)
    Label(w.kiriji, 19.sp, bold = true, color = InkSoft, align = TextAlign.Center)
    if (Glyphs.known(w.kanji, m.save)) Label(w.kanji, 30.sp, color = Violet)
}
private fun full(w: Word) = "${w.kana} · ${w.kiriji}"

@Composable
private fun Asker(right: Boolean?) = Face(Person.GIRL, happy = right == true, size = 104.dp, back = Color(0xFFFFD9E3))

/** The sound stands beside the word and keeps its place while it may not be heard yet: nothing moves after the answer. */
@Composable
private fun Question(m: GameModel, w: Word, ask: String, toRussian: Boolean, right: Boolean?) = Sheet {
    Label(ask, 15.sp, color = Pink, bold = true)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (m.voice.ready) Spacer(Modifier.width(48.dp))
        Box(Modifier.weight(1f), Alignment.Center) { if (toRussian) Written(m, w) else Label(w.ru, if (w.ru.length > 12) 24.sp else 34.sp, bold = true, align = TextAlign.Center) }
        if (m.voice.ready) Box(Modifier.size(48.dp)) { if (toRussian || right != null) SoundButton { m.voice.say(w.say) } }
    }
}

/** After the answer. A right one goes on by itself, a wrong one waits: there is something to read. */
@Composable
private fun Verdict(m: GameModel, c: Card, right: Boolean?, ja: String, ru: String, wait: Long = 1300, missed: List<Word> = emptyList()) {
    if (right == null) return
    if (right) LaunchedEffect(Unit) { delay(wait); m.next(c) }
    val praise = remember { Texts.right.random() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(if (right) praise else Texts.wrong(ja, ru), 18.sp, bold = true, color = if (right) LeafDark else Red, align = TextAlign.Center)
        if (!right) Label(if (missed.isEmpty()) Texts.comesBack else Texts.missed(missed), 14.sp, color = InkSoft, align = TextAlign.Center)
        Candy({ m.next(c) }, Modifier.fillMaxWidth(), if (right) Leaf else Pink, if (right) LeafDark else PinkDark) { Label(Texts.next, 19.sp, bold = true, color = Color.White) }
    }
}

// ---------------------------------------------------------------- sentences

/** As the player can read it: in kanji — if all of them are learnt, otherwise in kana. */
fun shown(w: JaWord, m: GameModel) = if (w.parts.all { (text, ruby) -> ruby == null || text.all { "$it" in m.save.kanji } }) w.text else w.kana

/** Written in the kanji the player is learning: then the reading isn't given, it is a part of the question. */
private fun unaided(w: JaWord, m: GameModel) = Glyphs.unaided(w, m.save).isNotEmpty()

/** The sentence word by word, the kiriji under each. [gloss] — which words are explained, too. [ask] — it is a question: no reading under the kanji that are known. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sentence(m: GameModel, tokens: List<Token>, ask: Boolean = false, gloss: (Token) -> Boolean) = FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (t in tokens) Column(Modifier.widthIn(max = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(shown(t.ja, m), 26.sp)
        if (!t.ja.isMark) Label(if (ask && unaided(t.ja, m)) "？" else t.ja.kiriji, 14.sp, bold = true, color = InkSoft)
        if (gloss(t)) (t.gloss ?: t.particle?.gloss)?.let { Label(it, 12.sp, color = if (t.particle != null) SkyDark else PinkDark, align = TextAlign.Center) }
    }
}
/** The one word of the sentence the player hasn't met yet. */
private fun stranger(m: GameModel): (Token) -> Boolean = { t -> t.word != null && t.word!!.id !in m.save.words }

@Composable
private fun ShowPhrase(m: GameModel, c: PhraseCard.Show) {
    LaunchedEffect(Unit) { m.voice.say(c.phrase.say) }
    Page({ Candy({ m.next(c) }, Modifier.fillMaxWidth()) { Label(Texts.next, 19.sp, bold = true, color = Color.White) } }) {
        Sheet {
            Label(Texts.newPhrase, 15.sp, color = Pink, bold = true)
            Label(c.phrase.pattern.title, 20.sp, bold = true, align = TextAlign.Center)
            Formula(m, c.phrase.pattern)
            Label(Texts.forExample, 14.sp, color = InkSoft)
            Sentence(m, c.phrase.sentence.tokens) { true }
            Label(c.phrase.ru, 20.sp, bold = true, align = TextAlign.Center)
            if (m.voice.ready) SoundButton { m.voice.say(c.phrase.say) }
        }
    }
}

@Composable
private fun PhraseMeaning(m: GameModel, c: PhraseCard.Meaning) {
    var picked by remember { mutableStateOf<Phrase?>(null) }
    var missed by remember { mutableStateOf<List<Word>>(emptyList()) }
    LaunchedEffect(Unit) { m.voice.say(c.phrase.say) }
    val right = picked?.let { it === c.phrase }
    Page({ Verdict(m, c, right, c.phrase.tiles.joinToString(" ") { it.kiriji }, c.phrase.ru, 1700, missed) }, body = {
        Answers(c.options, c.phrase, picked, { it.ru }, lines = true) { picked = it; missed = if (it === c.phrase) emptyList() else c.phrase.missed(it); m.answer(it === c.phrase, missed = missed) }
    }) {
        Sheet {
            Label(Texts.phraseMeans, 15.sp, color = Pink, bold = true)
            Sentence(m, c.phrase.sentence.tokens, right == null, if (right == false) ({ true }) else stranger(m))
            if (m.voice.ready) SoundButton { m.voice.say(c.phrase.say) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhraseBuild(m: GameModel, c: PhraseCard.Build) {
    var taken by remember { mutableStateOf<List<Int>>(emptyList()) }
    var right by remember { mutableStateOf<Boolean?>(null) }
    var missed by remember { mutableStateOf<List<Word>>(emptyList()) }
    val need = c.phrase.tiles.size
    Page({ Verdict(m, c, right, c.phrase.tiles.joinToString(" ") { it.kiriji }, c.phrase.ru, 2200, missed) }, body = {
        FlowRow(Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(20.dp)).background(when (right) { true -> LeafSoft; false -> RedSoft; null -> Color(0xFFFBDDE5) }).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (i in taken) WordTile(m, c.tiles[i], true, right == null) { if (right == null) taken = taken - i }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            c.tiles.forEachIndexed { i, t ->
                WordTile(m, t, i !in taken, right == null) {
                    if (right == null && i !in taken && taken.size < need) {
                        taken = taken + i
                        if (taken.size == need) { val order = taken.map { c.tiles[it] }; val ok = c.phrase.same(order); if (!ok) missed = c.phrase.missed(order); right = ok; m.answer(ok, missed = missed); m.voice.say(c.phrase.say) }
                    }
                }
            }
        }
    }) {
        Sheet {
            Label(Texts.phraseBuild, 15.sp, color = Pink, bold = true)
            Label(c.phrase.ru, 24.sp, bold = true, align = TextAlign.Center)
            if (right != null && m.voice.ready) SoundButton { m.voice.say(c.phrase.say) }
            if (right == false) Sentence(m, c.phrase.sentence.tokens) { true }
        }
    }
}

/** A word on a tile; taken away it leaves its place empty, so that the others don't jump. */
@Composable
private fun WordTile(m: GameModel, w: JaWord, here: Boolean, ask: Boolean, onClick: () -> Unit) = Column(
    Modifier.clip(RoundedCornerShape(16.dp)).background(if (here) Color.White else Color(0x22FFFFFF)).clickable(enabled = here, role = Role.Button, onClick = onClick).padding(12.dp, 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
) { Label(shown(w, m), 20.sp, color = if (here) Ink else Color.Transparent); Label(if (ask && unaided(w, m)) "？" else w.kiriji, 13.sp, bold = true, color = if (here) InkSoft else Color.Transparent) }

// ---------------------------------------------------------------- the end

@Composable
private fun Summary(m: GameModel, r: Round) = Page({
    NextButtons(m)
}) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (p in Person.family) Face(p, happy = true, size = 88.dp, back = Color(0xFFFFD9E3)) }
    Sheet {
        Label(Texts.roundOver, 24.sp, bold = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Art.kotoIcon, 34.dp); Label("+${Texts.koto(m.earned)}", 22.sp, bold = true, color = Pink) }
        if (r.learnt > 0) Label(Texts.learnt(r.learnt), 17.sp, bold = true, color = LeafDark)
        val signs = r.newSigns.map { it.text } + r.newGlyphs.map { it.text }
        if (signs.isNotEmpty()) {
            Label(Texts.newSigns, 15.sp, color = InkSoft)
            Label(signs.joinToString("  "), 38.sp, align = TextAlign.Center)
        }
        if (r.newWords.isNotEmpty()) { Label(Texts.newWords, 15.sp, color = InkSoft); for (w in r.newWords) Label("${full(w)} — ${w.ru}", 17.sp, align = TextAlign.Center) }
        if (r.newPhrases.isNotEmpty()) { Label(Texts.newPhrases, 15.sp, color = InkSoft); for (p in r.newPhrases) { Label(p.pattern.title, 16.sp, bold = true, align = TextAlign.Center); Label("${p.tiles.joinToString(" ") { it.kiriji }} — ${p.ru}", 15.sp, color = InkSoft, align = TextAlign.Center) } }
    }
}
