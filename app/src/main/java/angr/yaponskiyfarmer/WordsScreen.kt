package angr.yaponskiyfarmer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.learn.Deck
import angr.yaponskiyfarmer.core.learn.Strand
import angr.yaponskiyfarmer.core.learn.Word
import angr.yaponskiyfarmer.core.learn.Words

/** All the decks: a tap on a deck opens its words, the switch — whether its words come in the cards. A tap on a word says it. */
@Composable
fun WordsScreen(m: GameModel) = Column(Modifier.fillMaxSize().background(PinkSoft).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Header(Texts.words, { m.back() }, Texts.known(Words.n5.count { it.id in m.save.words }, Words.n5.size)) { RoundButton("?") { m.openHelp("decks") } }
    val open = remember { mutableStateListOf("start") }
    val task = remember(m.save) { m.task(Strand.WORDS) }
    if (task != null) Candy({ m.study(task) }, Modifier.padding(top = 10.dp).widthIn(max = 560.dp).fillMaxWidth()) { Label("${Texts.study}: ${Texts.task(task).lowercase()}", 17.sp, bold = true, color = Color.White) }
    LazyColumn(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!m.voice.ready) item { Label(Texts.noVoice, 13.sp, color = InkSoft, modifier = Modifier.padding(4.dp)) }
        for (d in Words.decks) {
            item(key = "deck:${d.id}") { DeckRow(m, d, d.id in open) { if (!open.remove(d.id)) open += d.id } }
            if (d.id in open) items(d.words, key = { it.id }) { WordRow(m, it) }
        }
    }
}

@Composable
private fun DeckRow(m: GameModel, d: Deck, open: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFFFD9E3)).clickable(onClick = onClick).padding(14.dp, 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    val on = d.id !in m.save.off
    Label(if (open) "–" else "+", 20.sp, bold = true, color = PinkDark, modifier = Modifier.width(16.dp))
    Column(Modifier.weight(1f)) {
        Label(d.title, 17.sp, bold = true, color = if (on) Ink else InkSoft)
        Label(Texts.known(d.words.count { it.id in m.save.words }, d.words.size) + if (on) "" else " · ${Texts.deckOff}", 13.sp, color = InkSoft)
    }
    if (d.exam) Switch(on, { m.toggleDeck(d.id) }, colors = SwitchDefaults.colors(checkedTrackColor = Leaf, uncheckedTrackColor = Grey, uncheckedBorderColor = GreyDark, uncheckedThumbColor = Paper))
}

@Composable
fun WordRow(m: GameModel, w: Word) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Paper).clickable(enabled = m.voice.ready) { m.voice.say(w.say) }.padding(14.dp, 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    val level = m.save.words[w.id]?.level ?: 0
    Column(Modifier.weight(1f)) {
        Label(w.kiriji, if (w.kiriji.length > 12) 16.sp else 19.sp, bold = true)
        Label(if (w.kanji == w.kana) w.kana else "${w.kana} · ${w.kanji}", 12.sp, color = InkSoft)
    }
    Label(w.ru, 15.sp, modifier = Modifier.weight(1.1f))
    if (w.id in m.save.wanted) Label("+", 20.sp, bold = true, color = Pink)
    else Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (i in 1..Balance.LEVEL_MAX) Box(Modifier.size(8.dp).clip(CircleShape).background(if (i <= level) Leaf else Grey)) }
}
