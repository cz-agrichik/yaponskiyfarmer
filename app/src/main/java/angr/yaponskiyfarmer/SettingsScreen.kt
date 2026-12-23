package angr.yaponskiyfarmer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.game.Language

/** Who plays, in what language, under what account — and the beginning again. */
@Composable
fun SettingsScreen(m: GameModel) = Page(Texts.settings, null, m, "settings") {
    Part(Texts.you) {
        BasicTextField(m.save.name, { m.setName(it) }, Modifier.fillMaxWidth().clip(CircleShape).background(PinkSoft).padding(18.dp, 13.dp), singleLine = true,
            textStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 17.sp, color = Ink),
            decorationBox = { field -> Box { if (m.save.name.isEmpty()) Label(Texts.yourName, 17.sp, color = InkSoft); field() } })
        Label(Texts.nameAbout(m.save), 14.sp, color = InkSoft)
    }
    Part(Texts.language) {
        for (l in Language.entries) {
            val on = l == m.save.language
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) PinkSoft else Color.Transparent).clickable(role = Role.RadioButton) { m.setLanguage(l) }.padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(20.dp).border(2.5.dp, if (on) Pink else Grey, CircleShape), Alignment.Center) { if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(Pink)) }
                Label(l.own, 17.sp, bold = on)
            }
        }
        Label(Texts.languageAbout, 14.sp, color = InkSoft)
    }
    // no accounts yet: when they come, the button starts to work and the same card shows who is in and how to leave
    Part(Texts.account) {
        Label(Texts.noAccount, 15.sp)
        Candy({}, Modifier.fillMaxWidth(), enabled = false) { Label(Texts.signIn, 17.sp, bold = true, color = InkSoft) }
        Label(Texts.accountSoon, 14.sp, color = InkSoft)
    }
    Part(Texts.restart) {
        var ask by remember { mutableStateOf<Boolean?>(null) }
        Fresh(m, false, ask) { ask = it }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Grey))
        Fresh(m, true, ask) { ask = it }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(Texts.version(BuildConfig.VERSION_NAME), 13.sp, color = InkSoft, modifier = Modifier.weight(1f))
        Label(Texts.sources, 13.sp, bold = true, color = SkyDark, modifier = Modifier.clip(CircleShape).clickable(role = Role.Button) { m.openHelp("sources") }.padding(10.dp, 8.dp))
    }
}

@Composable
private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Label(title, 19.sp, bold = true)
    content()
}

/** One of the two ways to begin again. It asks once more: there is no way back. */
@Composable
private fun Fresh(m: GameModel, all: Boolean, ask: Boolean?, onAsk: (Boolean?) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Label(Texts.restartTitle(all), 17.sp, bold = true, color = if (all) Red else Ink)
    Label(Texts.restartGone(all), 14.sp)
    Label(Texts.restartStays(all, m.save), 14.sp, bold = true, color = LeafDark)
    if (ask != all) Candy({ onAsk(all) }, Modifier.fillMaxWidth(), if (all) Red else Pink, if (all) Color(0xFFA83632) else PinkDark) { Label(Texts.restartTitle(all), 16.sp, bold = true, color = Color.White) }
    else {
        Label(Texts.restartSure(all), 15.sp, bold = true, color = Red)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Candy({ onAsk(null) }, Modifier.weight(1f), Leaf, LeafDark) { Label(Texts.no, 16.sp, bold = true, color = Color.White) }
            Candy({ m.restart(all) }, Modifier.weight(1f), Red, Color(0xFFA83632)) { Label(Texts.yes, 16.sp, bold = true, color = Color.White) }
        }
    }
}
