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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.learn.Card
import angr.yaponskiyfarmer.core.learn.Kana
import angr.yaponskiyfarmer.core.learn.Kiriji
import angr.yaponskiyfarmer.core.learn.Word
import kotlinx.coroutines.delay

@Composable
fun LearnScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(16.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton("×") { m.back() }
        val p by animateFloatAsState(if (m.card == null) 1f else m.progress)
        Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).clip(CircleShape).background(Leaf)) }
        Pill(Art.kotoIcon, "${m.earned}")
    }
    val card = m.card
    if (card == null) Summary(m) else key(card) {
        when (card) {
            is Card.Intro -> IntroCard(m, card)
            is Card.Choice -> ChoiceCard(m, card)
            is Card.Build -> BuildCard(m, card)
        }
    }
}

/** The middle of the screen (scrolls when it doesn't fit) and what is pinned to the bottom. */
@Composable
private fun ColumnScope.Page(bottom: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
    Box(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 118.dp), Alignment.BottomCenter) { bottom() }
}

@Composable
private fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Paper).padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content,
)

@Composable
private fun ColumnScope.IntroCard(m: GameModel, c: Card.Intro) {
    LaunchedEffect(Unit) { m.voice.say(c.word.say) }
    Page({ Candy({ m.next(c) }, Modifier.fillMaxWidth()) { Label(Texts.gotIt, 19.sp, bold = true, color = Color.White) } }) {
        Face(Person.GRANNY, happy = true, size = 132.dp, back = Color(0xFFEDE4F5))
        Sheet {
            Label(Texts.newWord, 15.sp, color = Pink, bold = true)
            Label(c.word.kiriji, 46.sp, bold = true, align = TextAlign.Center)
            KnownKana(m, c.word)
            Label(c.word.ru, 22.sp, align = TextAlign.Center)
            if (m.voice.ready) SoundButton { m.voice.say(c.word.say) }
            for (n in Kiriji.notes(c.word.kiriji)) Label(Texts.note(n), 14.sp, color = InkSoft, align = TextAlign.Center)
        }
    }
}

@Composable
private fun ColumnScope.ChoiceCard(m: GameModel, c: Card.Choice) {
    var picked by remember { mutableStateOf<Word?>(null) }
    if (c.toRussian) LaunchedEffect(Unit) { m.voice.say(c.word.say) }
    val right = picked?.let { it === c.word }
    Page({ Verdict(m, c, right) }) {
        Question(m, c.word, if (c.toRussian) Texts.whatMeans else Texts.howSay, if (c.toRussian) c.word.kiriji else c.word.ru, c.toRussian, right)
        for (o in c.options) {
            val good = picked != null && o === c.word
            val bad = picked === o && !good
            Label(
                if (c.toRussian) o.ru else o.kiriji, 20.sp, bold = true, align = TextAlign.Center,
                color = if (picked != null && !good && !bad) InkSoft else Ink,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (good) LeafSoft else if (bad) RedSoft else Paper)
                    .border(2.dp, if (good) Leaf else if (bad) Red else Color(0xFFF6D3DD), RoundedCornerShape(20.dp))
                    .clickable(enabled = picked == null, role = Role.Button) {
                        if (picked == null) { picked = o; m.answer(o === c.word); m.voice.say(c.word.say) }   // two quick taps — one answer
                    }.padding(12.dp, 13.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.BuildCard(m: GameModel, c: Card.Build) {
    var taken by remember { mutableStateOf<List<Int>>(emptyList()) }
    var right by remember { mutableStateOf<Boolean?>(null) }
    val need = c.word.syllables.size
    Page({ Verdict(m, c, right) }) {
        Question(m, c.word, Texts.buildIt, c.word.ru, false, right)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 0 until need) {
                val i = taken.getOrNull(n)
                Tile(i?.let { c.tiles[it] } ?: "", when { right == true -> LeafSoft; right == false -> RedSoft; i == null -> Color(0xFFFBDDE5); else -> Paper }) {
                    if (right == null && i != null) taken = taken - i
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            c.tiles.forEachIndexed { i, t ->
                if (i in taken) Tile("", Color.Transparent) {} else Tile(t, Color.White) {
                    if (right == null && taken.size < need) {
                        taken = taken + i
                        if (taken.size == need) {
                            val ok = taken.joinToString("") { c.tiles[it] } == c.word.kiriji
                            right = ok
                            m.answer(ok)
                            m.voice.say(c.word.say)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(text: String, back: Color, onClick: () -> Unit) = Box(
    Modifier.size(68.dp, 58.dp).clip(RoundedCornerShape(18.dp)).background(back).clickable(enabled = text.isNotEmpty(), role = Role.Button, onClick = onClick), Alignment.Center,
) { Label(text, 21.sp, bold = true) }

/** The word in kana — as soon as all its signs are met in the alphabet. */
@Composable
private fun KnownKana(m: GameModel, w: Word) { if (Kana.readable(w.kana, m.save)) Label(w.kana, 24.sp, color = SkyDark) }

@Composable
private fun Question(m: GameModel, w: Word, ask: String, big: String, sound: Boolean, right: Boolean?) {
    Face(Person.GIRL, happy = right == true, size = 104.dp, back = Color(0xFFFFD9E3))
    Sheet {
        Label(ask, 15.sp, color = Pink, bold = true)
        Label(big, if (big.length > 12) 28.sp else 38.sp, bold = true, align = TextAlign.Center)
        if (sound || right != null) KnownKana(m, w)
        if (m.voice.ready && (sound || right != null)) SoundButton { m.voice.say(w.say) }
    }
}

/** After the answer. A right one goes on by itself, a wrong one waits: there is something to read. */
@Composable
private fun Verdict(m: GameModel, c: Card, right: Boolean?) {
    if (right == null) return
    if (right) LaunchedEffect(Unit) { delay(1300); m.next(c) }
    val praise = remember { Texts.right.random() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(if (right) praise else Texts.wrong(c.word.kiriji, c.word.ru), 18.sp, bold = true, color = if (right) LeafDark else Red, align = TextAlign.Center)
        if (!right) Label(Texts.comesBack, 14.sp, color = InkSoft, align = TextAlign.Center)
        Candy({ m.next(c) }, Modifier.fillMaxWidth(), if (right) Leaf else Pink, if (right) LeafDark else PinkDark) { Label(Texts.next, 19.sp, bold = true, color = Color.White) }
    }
}

@Composable
private fun ColumnScope.Summary(m: GameModel) = Page({
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.startRound() }, Modifier.weight(1f), Sky, SkyDark) { Label(Texts.again, 17.sp, bold = true, color = Color.White) }
        Candy({ m.home() }, Modifier.weight(1f)) { Label(Texts.toFarm, 17.sp, bold = true, color = Color.White) }
    }
}) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (p in Person.entries) Face(p, happy = true, size = 96.dp, back = Color(0xFFFFD9E3)) }
    Sheet {
        Label(Texts.roundOver, 24.sp, bold = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Art.kotoIcon, 34.dp); Label("+${Texts.koto(m.earned)}", 22.sp, bold = true, color = Pink) }
        Label(Texts.kotoAbout, 14.sp, color = InkSoft, align = TextAlign.Center)
        if (m.newWords.isNotEmpty()) {
            Label(Texts.met(m.newWords.size), 16.sp, bold = true)
            for (w in m.newWords) Label("${w.kiriji} — ${w.ru}", 17.sp, align = TextAlign.Center)
        }
    }
}
