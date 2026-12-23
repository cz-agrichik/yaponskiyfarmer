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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.help.GrammarPoint
import angr.yaponskiyfarmer.core.help.N5
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.learn.Level.Stop
import angr.yaponskiyfarmer.core.school.Lesson
import angr.yaponskiyfarmer.core.school.Mood

private val Board = Color(0xFFFFF8EC)
private fun color(k: Strand) = when (k) { Strand.HIRAGANA -> Pink; Strand.KATAKANA -> Sky; Strand.WORDS -> Leaf; Strand.GRAMMAR -> Gold; Strand.KANJI -> Violet; Strand.IDEAS -> Color(0xFFE88F5A) }

/** A page on cream paper: the school and the settings. */
@Composable
fun Page(title: String, sub: String?, m: GameModel, help: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(Board).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Header(title, { m.back() }, sub) { RoundButton("?") { m.openHelp(help) } }
    Column(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** The school: where we are on the way to N5, what we study, what is behind and what comes next. */
@Composable
fun SchoolScreen(m: GameModel) = Page(Texts.school, null, m, "school") {
    val s = m.save
    val parts = remember(s) { Level.parts(s) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(Texts.percent(Level.share(s)), 34.sp, bold = true, color = PinkDark)
            Label(Texts.wayToN5, 16.sp, modifier = Modifier.weight(1f).padding(bottom = 6.dp))
        }
        // each part is as wide as its share of the way
        Row(Modifier.fillMaxWidth().height(16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (p in parts) Box(Modifier.weight(p.strand.weight.toFloat()).fillMaxHeight().clip(CircleShape).background(color(p.strand).copy(alpha = .2f))) { Box(Modifier.fillMaxHeight().fillMaxWidth(p.share).background(color(p.strand))) }
        }
        for (pair in parts.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (p in pair) Tile(p, Modifier.weight(1f)) { m.openStrand(p.strand) } }
    }
    val task = remember(s) { m.task() }
    if (task != Task.Rest) Candy({ m.study(task) }, Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Label(Texts.study, 19.sp, bold = true, color = Color.White); Label(Texts.task(task), 14.sp, color = Color.White, align = TextAlign.Center) }
    } else Label(Texts.task(task), 16.sp, bold = true, color = LeafDark, modifier = Modifier.padding(start = 4.dp))

    PlanCard(m)
    val road = remember(s.plan) { Level.road(s) }
    if (road.isNotEmpty()) {
        Label(Texts.road, 19.sp, bold = true, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        Label(Texts.roadAbout, 14.sp, color = InkSoft, modifier = Modifier.padding(horizontal = 4.dp))
        val here = road.indexOfFirst { !Level.done(it, s) }
        Column { road.forEachIndexed { i, x -> StopRow(m, x, here = i == here, last = i == road.size - 1) } }
    }
}

/** What we study: the subjects, how much of each, and a button for each by itself. */
@Composable
private fun PlanCard(m: GameModel) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val s = m.save
    var stuck by remember { mutableStateOf(false) }
    Label(Texts.plan, 19.sp, bold = true)
    Label(if (stuck) Texts.planLast else Texts.planAbout, 14.sp, bold = stuck, color = if (stuck) Red else InkSoft)
    val on = Strand.taught.filter { s.learns(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((name, set) in listOf(Texts.planAll to Strand.taught, Texts.planLetters to listOf(Strand.HIRAGANA, Strand.KATAKANA), Texts.planKanji to listOf(Strand.KANJI), Texts.planWords to listOf(Strand.WORDS), Texts.planLessons to listOf(Strand.IDEAS, Strand.GRAMMAR)))
            (set.size == on.size && set.all { it in on }).let { now ->
                Label(name, 13.sp, bold = true, color = if (now) Color.White else InkSoft, align = TextAlign.Center, modifier = Modifier.weight(1f).clip(CircleShape).background(if (now) Pink else PinkSoft).clickable(role = Role.Button) { stuck = false; m.learnOnly(set) }.padding(vertical = 8.dp))
            }
    }
    for (k in Strand.taught) SubjectRow(m, k) { stuck = !m.setPace(k, it) }
}

@Composable
private fun SubjectRow(m: GameModel, k: Strand, onPace: (Pace) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
    val s = m.save
    val pace = s.pace(k)
    val task = remember(s) { m.task(k) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(color(k).copy(alpha = if (pace == Pace.OFF) .08f else .18f)), Alignment.Center) { Label(Texts.strandSign(k), 18.sp, bold = true, color = if (pace == Pace.OFF) InkSoft else color(k)) }
        Column(Modifier.weight(1f)) {
            Label(Texts.subject(k), 16.sp, bold = true, color = if (pace == Pace.OFF) InkSoft else Ink)
            Label(if (pace == Pace.OFF) Texts.notStudied else if (task != null) Texts.task(task) else Texts.waits(k, s), 13.sp, color = InkSoft)
        }
        if (pace != Pace.OFF && task != null) Label(Texts.study, 14.sp, bold = true, color = Color.White, modifier = Modifier.clip(CircleShape).background(color(k)).clickable(role = Role.Button) { m.study(task) }.padding(14.dp, 8.dp))
    }
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFFF6EFF3))) {
        for (p in Pace.entries) Label(Texts.pace(p), 13.sp, bold = p == pace, color = if (p == pace) Color.White else InkSoft, align = TextAlign.Center,
            modifier = Modifier.weight(1f).clip(CircleShape).background(if (p != pace) Color.Transparent else if (p == Pace.OFF) GreyDark else color(k)).clickable(role = Role.RadioButton) { onPace(p) }.padding(vertical = 6.dp))
    }
}

@Composable
private fun Tile(p: Part, modifier: Modifier, onClick: () -> Unit) = Column(modifier.clip(RoundedCornerShape(16.dp)).background(color(p.strand).copy(alpha = .13f)).clickable(role = Role.Button, onClick = onClick).padding(11.dp, 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Label(Texts.strandSign(p.strand), 17.sp, bold = true, color = color(p.strand)); Label(Texts.strand(p.strand), 14.sp, bold = true) }
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxHeight().fillMaxWidth(p.share).clip(CircleShape).background(color(p.strand))) }
    Label("${p.done} из ${p.all}", 13.sp, color = InkSoft)
}

/** A stop of the road: done, here, ahead. */
@Composable
private fun StopRow(m: GameModel, x: Stop, here: Boolean, last: Boolean) {
    val s = m.save
    val done = Level.done(x, s)
    val lesson = (x as? Stop.Talk)?.lesson
    val open = if (lesson != null) done || lesson.open(s) else done || when (x) { is Stop.Signs -> Course.open(x.signs[0], s); is Stop.Kanji -> Glyphs.open(x.list[0], s); else -> false }
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(18.dp)).background(if (here) Color.White else Color.Transparent)
            .clickable(enabled = open, role = Role.Button) { if (lesson != null) m.openLesson(lesson.id) else if (x is Stop.Signs) m.openAlphabet(x.alphabet) else m.openKanji() }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(30.dp).fillMaxHeight().drawBehind { if (!last) drawLine(if (done) Leaf else Grey, Offset(size.width / 2, size.height / 2), Offset(size.width / 2, size.height), 4.dp.toPx()) }, Alignment.Center) {
            Box(Modifier.size(if (here) 28.dp else 24.dp).clip(CircleShape).background(if (done) Leaf else if (here) Pink else if (open) Gold else Grey), Alignment.Center) { Label(if (done) "✓" else if (here) "★" else "", 13.sp, bold = true, color = Color.White) }
        }
        Column(Modifier.weight(1f).padding(vertical = 9.dp).alpha(if (open || here) 1f else .55f)) {
            if (here) Label(Texts.youAreHere, 12.sp, bold = true, color = Pink)
            if (lesson != null) {
                Label(lesson.title, 16.sp, bold = true)
                Label(if (open) lesson.about else Texts.needs(lesson, s), 13.sp, color = InkSoft)
            } else if (x is Stop.Signs) {
                Label(Texts.signs(x.alphabet, x.kind), 16.sp, bold = true, color = color(if (x.alphabet == Alphabet.HIRAGANA) Strand.HIRAGANA else Strand.KATAKANA))
                Label(Texts.known(x.signs.count { it.text in s.signs }, x.signs.size), 13.sp, color = InkSoft)
            } else if (x is Stop.Kanji) {
                Label(Texts.glyphs(x.list), 16.sp, bold = true, color = Violet)
                Label(Texts.known(x.list.count { it.text in s.kanji }, x.list.size), 13.sp, color = InkSoft)
            }
        }
        if (lesson != null) Box(Modifier.alpha(if (open) 1f else .45f)) { TeacherFace(lesson.teacher, if (done) Mood.HAPPY else Mood.CALM, 42.dp) } else Label(if (x is Stop.Signs) x.signs[0].text else (x as Stop.Kanji).list[0].text, 26.sp, bold = true, color = InkSoft, modifier = Modifier.width(42.dp), align = TextAlign.Center)
    }
}

/** The talks about writing, sounds and customs. */
@Composable
fun IdeasScreen(m: GameModel) = Level.part(Strand.IDEAS, m.save).let { p -> Page(Texts.strand(Strand.IDEAS), Texts.taken(p.done, p.all), m, "school") {
    for ((g, list) in Level.ideas.groupBy { it.group }) { Label(g, 17.sp, bold = true, color = PinkDark, modifier = Modifier.padding(start = 4.dp)); for (l in list) LessonRow(m, l) }
} }

@Composable
private fun LessonRow(m: GameModel, l: Lesson) {
    val done = l.id in m.save.lessons; val open = done || l.open(m.save)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).clickable(enabled = open, role = Role.Button) { m.openLesson(l.id) }.padding(12.dp, 9.dp).alpha(if (open) 1f else .55f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TeacherFace(l.teacher, if (done) Mood.HAPPY else Mood.CALM, 44.dp)
        Column(Modifier.weight(1f)) { Label(l.title, 16.sp, bold = true); Label(if (open) l.about else Texts.needs(l, m.save), 13.sp, color = InkSoft) }
        Label(if (done) "✓" else if (open) "›" else "", 20.sp, bold = true, color = if (done) LeafDark else InkSoft)
    }
}

/** All the grammar of N5: what is learnt, what has a lesson, what has only an article. */
@Composable
fun GrammarScreen(m: GameModel) = Level.part(Strand.GRAMMAR, m.save).let { p -> Page(Texts.strand(Strand.GRAMMAR), Texts.taken(p.done, p.all), m, "grammar") {
    Label(Texts.grammarAbout, 14.sp, color = InkSoft, modifier = Modifier.padding(horizontal = 4.dp))
    for ((g, list) in N5.grammar.groupBy { it.group }) { Label(g, 17.sp, bold = true, color = PinkDark, modifier = Modifier.padding(start = 4.dp)); for (x in list) PointRow(m, x) }
} }

@Composable
private fun PointRow(m: GameModel, g: GrammarPoint) {
    val lessons = Level.lessons(g)
    val next = lessons.firstOrNull { it.id !in m.save.lessons }
    val learnt = Level.learnt(g, m.save)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(2.dp, if (learnt) Leaf.copy(alpha = .6f) else Color.Transparent, RoundedCornerShape(16.dp)).clickable(role = Role.Button) { m.openHelp("g:${g.id}") }.padding(14.dp, 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) { Label(g.form, 17.sp, bold = true); Label(g.brief, 14.sp, color = InkSoft) }
        when {
            learnt -> Label("✓", 20.sp, bold = true, color = LeafDark)
            next != null && next.open(m.save) -> Label(Texts.lesson, 14.sp, bold = true, color = Color.White, modifier = Modifier.clip(CircleShape).background(Pink).clickable(role = Role.Button) { m.openLesson(next.id) }.padding(13.dp, 7.dp))
            next != null -> Label(Texts.lessonLater, 13.sp, color = InkSoft)
            else -> Label(Texts.onlyArticle, 13.sp, color = InkSoft)
        }
    }
}
