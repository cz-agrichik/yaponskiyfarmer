package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.Home
import angr.yaponskiyfarmer.core.art.People
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.art.Sprite
import angr.yaponskiyfarmer.core.game.Missions
import angr.yaponskiyfarmer.core.game.Style
import angr.yaponskiyfarmer.core.game.Treat
import angr.yaponskiyfarmer.core.game.Treats

/** The mission: what to grow, what to get for the family — and what opens then. */
@Composable
internal fun MissionPanel(m: GameModel) = Panel({ m.sheet = null }) {
    val s = m.save
    val x = Missions.now(s)
    val due = Treats.due(s)
    if (x == null) {
        // all the missions are over, but an old save may have missed something
        if (due.isEmpty()) Label(Texts.missionsOver, 21.sp, bold = true) else { Title(m, Texts.treatsLeft, "missions"); for (t in due) TreatCard(m, t) }
        Quiet(Texts.close) { m.sheet = null }
        return@Panel
    }
    val done = Missions.done(s)
    Title(m, Texts.missionTitle(x), "missions")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Face(Person.GRANNY, happy = done, size = 64.dp, back = Color(0xFFEDE4F5))
        Label(Texts.missionText(x), 14.sp, modifier = Modifier.weight(1f))
    }
    Bar(Missions.grown(s) / x.amount.toFloat(), Modifier.fillMaxWidth().height(16.dp))
    Label(Texts.missionCount(Missions.grown(s), x.amount), 15.sp, bold = true, color = if (Missions.full(s)) LeafDark else Ink)
    for (t in (due + listOfNotNull(x.treat)).distinct()) TreatCard(m, t)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(Texts.opens(x.opens), 15.sp, bold = true); Icon(Art.icon(x.opens), 24.dp)
    }
    if (done) Candy({ m.takeMission() }, Modifier.fillMaxWidth()) { Label(Texts.take, 18.sp, bold = true, color = Color.White) } else Quiet(Texts.close) { m.sheet = null }
}

/** One thing for the family: bought already, or what it costs and the way to choose. */
@Composable
private fun TreatCard(m: GameModel, t: Treat) {
    val got = Treats.chosen(m.save, t)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (got != null) LeafSoft else PinkSoft)
            .then(if (got == null) Modifier.clickable(role = Role.Button) { m.sheet = Sheet.Choice(t) } else Modifier).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(Treats.page(t).title, 16.sp, bold = true)
            if (got != null) Label(Texts.chosen(got), 14.sp, bold = true, color = LeafDark) else Needed(Art.kotoIcon, m.save.koto, t.koto)
        }
        if (got == null) Label(Texts.choose, 15.sp, bold = true, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (m.save.koto >= t.koto) Leaf else Pink).padding(14.dp, 9.dp))
    }
}

/** Three of a kind to choose from: a tap tells more about one, the button buys it. */
@Composable
internal fun TreatPanel(m: GameModel, t: Treat) = Panel({ m.sheet = null }) {
    val page = Treats.page(t)
    var picked by remember(t) { mutableStateOf(page.styles[0]) }
    Title(m, page.title, "missions")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Face(Person.GRANNY, happy = false, size = 56.dp, back = Color(0xFFEDE4F5))
        Label(page.why, 14.sp, modifier = Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (x in page.styles) Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(if (x === picked) PinkSoft else Color(0xFFF7F1F4)).border(3.dp, if (x === picked) Pink else Color.Transparent, RoundedCornerShape(18.dp))
                .clickable(role = Role.RadioButton) { picked = x }.padding(6.dp, 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val sprite = remember(x) { picture(x) }
            Fitted(sprite, Modifier.fillMaxWidth().height(if (t == Treat.TATAMI) 76.dp else 148.dp))
            Label(x.name, 13.sp, bold = true, align = TextAlign.Center, color = if (x === picked) PinkDark else Ink)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Ruby(picked.ja); Label(picked.ja.kiriji, 14.sp, bold = true, color = Pink) }
        if (m.voice.ready) SoundButton { m.voice.say(picked.ja.kana) }
    }
    Label(picked.about, 14.sp, modifier = Modifier.fillMaxWidth())
    val lacks = t.koto - m.save.koto
    if (lacks <= 0) Candy({ m.buy(picked) }, Modifier.fillMaxWidth()) { Label("${Texts.buyTreat}  ${t.koto}", 18.sp, bold = true, color = Color.White); Icon(Art.kotoIcon, 22.dp) }
    else {
        Label(Texts.petalsShort(lacks), 14.sp, color = InkSoft, align = TextAlign.Center)
        Candy({ m.sheet = null; m.study(m.task()) }, Modifier.fillMaxWidth()) { Label(Texts.study, 18.sp, bold = true, color = Color.White) }
    }
    Quiet(Texts.toMission) { m.sheet = Sheet.Mission }
}

private fun picture(x: Style): Sprite = Person.entries.firstOrNull { it.treat == x.of }?.let { People.dressed(it, x.id) } ?: Home.sample(x.id)

/** A picture as large as the place allows. */
@Composable
private fun Fitted(s: Sprite, modifier: Modifier) = Canvas(modifier) {
    val (l, t, r, b) = s.box
    val k = minOf(size.width / (r - l), size.height / (b - t))
    sprite(s, size.width / 2 - (l + r) / 2 * k, size.height / 2 - (t + b) / 2 * k, k)
}
