package angr.yaponskiyfarmer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.help.*
import angr.yaponskiyfarmer.core.learn.Kiriji
import angr.yaponskiyfarmer.core.read.Ja
import angr.yaponskiyfarmer.core.read.Script

private val Cream = Color(0xFFFFF8EC)
private val Card = Color.White

/** The player's cheat sheet (Help.NAME): the contents with a search ([id] null) or one article. The texts are in core/help. */
@Composable
fun HelpScreen(m: GameModel, id: String?) = Column(Modifier.fillMaxSize().background(Cream).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val a = id?.let { Help.article(it) }
    if (a == null) Contents(m) else ArticlePage(m, a)
}

@Composable
private fun ColumnScope.Contents(m: GameModel) {
    Header(Help.NAME, { m.back() }) { Face(Person.GIRL, happy = true, size = 48.dp, back = Color(0xFFFFD9E3)) }
    var query by rememberSaveable { mutableStateOf("") }
    BasicTextField(query, { query = it }, Modifier.padding(top = 10.dp).widthIn(max = 640.dp).fillMaxWidth().clip(CircleShape).background(Card).padding(18.dp, 12.dp), singleLine = true,
        textStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = Ink),
        decorationBox = { field -> Box { if (query.isEmpty()) Label(Texts.search, 16.sp, color = InkSoft); field() } })
    val found = remember(query) { Help.search(query) }
    LazyColumn(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (query.isNotBlank()) {
            if (found.isEmpty()) item { Label(Texts.nothing, 15.sp, color = InkSoft, modifier = Modifier.padding(8.dp)) }
            items(found, key = { it.id }) { ArticleRow(m, it) }
        } else for (g in Help.groups) {
            item(key = "group:$g") { Label(g, 18.sp, bold = true, color = PinkDark, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp)) }
            items(Help.articles.filter { it.group == g }, key = { it.id }) { ArticleRow(m, it) }
        }
    }
}

@Composable
private fun ArticleRow(m: GameModel, a: Article) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).clickable(role = Role.Button) { m.openHelp(a.id) }.padding(12.dp, 9.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Sign(a.icon, 38)
    Label(a.title, 16.sp, bold = true, modifier = Modifier.weight(1f))
    Label("›", 20.sp, color = InkSoft)
}

@Composable
private fun Sign(icon: String, size: Int) = Box(Modifier.size(size.dp).clip(CircleShape).background(PinkSoft), Alignment.Center) { Label(icon, (size * .48f).sp, bold = true, color = PinkDark) }

@Composable
private fun ColumnScope.ArticlePage(m: GameModel, a: Article) {
    Header(a.title, { m.back() }, "${Help.NAME} · ${a.group}") { Label(Texts.contents, 14.sp, bold = true, color = SkyDark, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { m.helpContents() }.padding(8.dp)) }
    val blocks = remember(a.id, m.save) { a.blocks(m.save) }
    LazyColumn(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth(), contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(blocks) { BlockView(m, it) }
        val i = Help.articles.indexOfFirst { it.id == a.id }
        if (i >= 0) item {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((n, arrow) in listOf(i - 1 to "‹ ", i + 1 to " ›")) {
                    val b = Help.articles.getOrNull(n)
                    if (b == null) Spacer(Modifier.weight(1f)) else Label(if (n < i) arrow + b.title else b.title + arrow, 14.sp, bold = true, color = SkyDark, align = if (n < i) TextAlign.Start else TextAlign.End,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Card).clickable(role = Role.Button) { m.openHelp(b.id) }.padding(12.dp))
                }
            }
        }
    }
}

private val inline = Regex("\\*\\*(.+?)\\*\\*|\\[\\[([^|\\]]+)\\|([^\\]]+)]]")

/** **bold** and [[id|links]]; a link may be inside the bold. */
private fun rich(text: String, open: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    fun put(t: String) {
        var from = 0
        for (x in inline.findAll(t)) {
            append(t.substring(from, x.range.first))
            val (bold, id, label) = x.destructured
            if (bold.isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { put(bold) }
            else withLink(LinkAnnotation.Clickable(id, TextLinkStyles(SpanStyle(color = SkyDark, fontWeight = FontWeight.ExtraBold))) { open(id) }) { append(label) }
            from = x.range.last + 1
        }
        append(t.substring(from))
    }
    put(text)
}

@Composable
private fun Rich(m: GameModel, text: String, modifier: Modifier = Modifier, size: TextUnit = 16.sp, color: Color = Ink, italic: Boolean = false) {
    val t = remember(text) { rich(text) { m.openHelp(it) } }
    Text(t, modifier, color = color, fontSize = size, lineHeight = size * 1.42f, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockView(m: GameModel, b: Block) {
    when (b) {
        is Block.Story -> Rich(m, b.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(PinkSoft).padding(16.dp, 13.dp), color = Color(0xFF7A4A5C), italic = true)
        is Block.Text -> Rich(m, b.text)
        is Block.Head -> Label(b.text, 19.sp, bold = true, modifier = Modifier.padding(top = 6.dp))
        is Block.Points -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { for (x in b.items) Row { Label("•", 16.sp, bold = true, color = Pink, modifier = Modifier.width(18.dp)); Rich(m, x, Modifier.weight(1f)) } }
        is Block.Steps -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            b.items.forEachIndexed { i, x -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Box(Modifier.size(26.dp).clip(CircleShape).background(Pink), Alignment.Center) { Label("${i + 1}", 14.sp, bold = true, color = Color.White) }; Rich(m, x, Modifier.weight(1f)) } }
        }
        is Block.Note -> Rich(m, b.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFE3F1F8)).padding(14.dp, 11.dp), 15.sp)
        is Block.Table -> TableView(b)
        is Block.Sample -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).clickable(enabled = m.voice.ready) { m.voice.say(b.example.ja.joinToString("") { it.text }) }.padding(14.dp, 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(Ja.line(b.example.ja, Script.KIRIJI), 18.sp, bold = true)
            Label("${Ja.line(b.example.ja, Script.KANJI)}   ${Ja.line(b.example.ja, Script.KANA)}", 13.sp, color = InkSoft)
            Label(b.example.ru, 15.sp, color = PinkDark)
        }
        is Block.Links -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (id in b.ids) Help.article(id)?.let { a -> Label(a.title, 14.sp, bold = true, color = SkyDark, modifier = Modifier.clip(CircleShape).background(Card).clickable(role = Role.Button) { m.openHelp(id) }.padding(13.dp, 8.dp)) }
        }
        is Block.WordList -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { for (w in b.words) WordRow(m, w) }
        is Block.Button -> Candy({ m.act(b.act) }, Modifier.fillMaxWidth()) { Label(b.text, 16.sp, bold = true, color = Color.White, align = TextAlign.Center) }
        is Block.KanaTable -> Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Card).padding(6.dp)) {
            for (row in b.rows) Row { for (k in row) Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(enabled = k.isNotEmpty() && m.voice.ready) { m.voice.say(k) }.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(k, 23.sp); Label(if (k.isEmpty()) "" else Kiriji.of(k), 13.sp, color = PinkDark, bold = true)
            } }
        }
        is Block.BigKanji -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val k = b.kanji
            Label("${k.sign}", 92.sp)
            Label(k.ru, 20.sp, bold = true, align = TextAlign.Center)
            for ((name, list) in listOf("Кунные чтения (японские)" to k.kun, "Онные чтения (китайские)" to k.on)) if (list.isNotEmpty()) {
                Label(name, 13.sp, color = InkSoft)
                Label(list.joinToString(", ") { "${k.kiriji(it)} ($it)" }, 16.sp, align = TextAlign.Center)
            }
        }
        Block.KanjiGrid -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((g, list) in N5.kanji.groupBy { it.group }) {
                Label(g, 15.sp, bold = true, color = PinkDark)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (k in list) Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (k.core) Card else Color(0xFFF6E6D2)).clickable(role = Role.Button) { m.openHelp("k:${k.sign}") }, Alignment.Center) { Label("${k.sign}", 25.sp) }
                }
            }
        }
        Block.GrammarList -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((g, list) in N5.grammar.groupBy { it.group }) {
                Label(g, 16.sp, bold = true, color = PinkDark, modifier = Modifier.padding(top = 6.dp))
                for (x in list) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).clickable(role = Role.Button) { m.openHelp("g:${x.id}") }.padding(14.dp, 9.dp)) { Label(x.form, 17.sp, bold = true); Label(x.brief, 14.sp, color = InkSoft) }
            }
        }
    }
}

/** The columns are as wide as their longest text asks. */
@Composable
private fun TableView(t: Block.Table) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)) {
    val width = t.head.indices.map { c -> (listOf(t.head) + t.rows).maxOf { it[c].length }.coerceIn(7, 26).toFloat() }
    Row(Modifier.background(PinkSoft).padding(12.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { t.head.forEachIndexed { c, x -> Label(x, 13.sp, bold = true, color = PinkDark, modifier = Modifier.weight(width[c])) } }
    t.rows.forEachIndexed { r, row -> Row(Modifier.background(if (r % 2 == 1) Color(0xFFFFFAF4) else Card).padding(12.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEachIndexed { c, x -> Label(x, 14.sp, bold = c == 0, modifier = Modifier.weight(width[c])) } } }
}
