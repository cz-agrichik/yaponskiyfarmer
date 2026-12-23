package angr.yaponskiyfarmer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.FarmScene
import angr.yaponskiyfarmer.core.art.Fit
import angr.yaponskiyfarmer.core.art.Iso
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.art.Sprite
import angr.yaponskiyfarmer.core.art.View
import angr.yaponskiyfarmer.core.art.Village
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Look
import angr.yaponskiyfarmer.core.game.Missions
import angr.yaponskiyfarmer.core.game.Order
import angr.yaponskiyfarmer.core.game.Orders
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.game.Tutorial.Target
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.Task
import angr.yaponskiyfarmer.core.school.Lessons
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sin

/** How the player moved the farm with two fingers: the scale and the shift of the farm's picture. */
private class Camera {
    var zoom by mutableFloatStateOf(1f)
    var shift by mutableStateOf(Offset.Zero)

    fun move(centre: Offset, pan: Offset, by: Float, fit: Fit, size: Size) {
        val z = (zoom * by).coerceIn(1f, 3f)
        val home = Offset(fit.x, fit.y)
        val at = home + shift
        val s = centre + (at - centre) * (z / zoom) + pan - home
        zoom = z
        shift = Offset(s.x.coerceIn(-size.width * z / 2, size.width * z / 2), s.y.coerceIn(-size.height * z / 2, size.height * z / 2))
        if (z == 1f) shift = Offset(shift.x.coerceIn(-size.width * .1f, size.width * .1f), shift.y.coerceIn(-size.height * .15f, size.height * .15f))
    }
}

@Composable
fun FarmScreen(m: GameModel) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val size = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
    val lesson = Tutorial.step(m.save)
    val wide = maxWidth > maxHeight
    val top = with(density) { (bars.calculateTopPadding() + 64.dp).toPx() }
    val bottom = with(density) { (bars.calculateBottomPadding() + (if (lesson != null) 272.dp else 186.dp) + if (wide) 0.dp else 58.dp).toPx() }
    val fit = remember(size, top, bottom) { Fit.of(size.width, size.height, top, bottom) }
    val camera = remember(size) { Camera() }

    // the seconds for the panels: the hint, «the rice is ripe»
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val task = remember(m.save, now / 10_000) { m.task() }
    FarmCanvas(m, fit, size, camera, news = remember(m.save) { Lessons.next(m.save) != null })

    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); m.tick(); delay(500) } }
    val clock = maxOf(now, m.save.plots.maxOf { it.sownAt ?: 0 })
    val target = Tutorial.target(m.save, clock)

    Column(Modifier.fillMaxSize().padding(bars).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(Art.kotoIcon, "${m.save.koto}")
            Pill(Art.coinIcon, "${m.save.coins}")
            Spacer(Modifier.weight(1f))
            SideButton({ m.openSettings() }) { Icon(Art.gearIcon, 30.dp) }
            SideButton({ m.openHelp() }, target == Target.HELP) { Label("?", 24.sp, bold = true, color = Pink) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { MissionChip(m, target == Target.MISSION); Barn(m) }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SideButton({ m.openSchool() }, target == Target.SCHOOL) { Icon(Art.schoolIcon, 32.dp) }
                SideButton({ m.openLibrary() }) { Icon(Art.bookIcon, 30.dp) }
                if (BuildConfig.DEBUG) SideButton({ m.sheet = Sheet.Test }) { Label("тест", 12.sp, color = InkSoft) }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.widthIn(max = if (wide) 660.dp else 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally)) {
            if (lesson != null) StepCard(m, lesson, clock) else HintCard(m, clock, task)
            val onLearn = target == Target.STUDY
            val onWork = target == Target.RAIN || target == Target.ORDERS
            // the arrow stands over its button; when the phone lies all three are in one row
            Spacer(Modifier.height(if (onLearn || (wide && onWork)) 34.dp else 10.dp))
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { StudyButton(m, target, task); WorkButtons(m, target, clock) }
            else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { StudyButton(m, target, task) }
                Spacer(Modifier.height(if (onWork) 34.dp else 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { WorkButtons(m, target, clock) }
            }
        }
    }

    when (val sheet = m.sheet) {
        is Sheet.Square -> when (Farm.look(m.save, sheet.i, clock)) {
            Look.HOUSE -> {}
            Look.CLOSED -> LandPanel(m, sheet.i)
            Look.BARE -> BuildPanel(m, sheet.i)
            Look.EMPTY, Look.GROWING, Look.RIPE -> BedPanel(m, sheet.i, clock)
        }
        Sheet.Orders -> OrdersPanel(m, clock)
        Sheet.Mission -> MissionPanel(m)
        Sheet.Test -> TestPanel(m)
        null -> {}
    }
}

/** What lies in the barn: the crops known by now. */
@Composable
private fun Barn(m: GameModel) = Row(Modifier.clip(CircleShape).background(Paper.copy(alpha = .94f)).padding(10.dp, 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    for (c in Farm.known(m.save)) { Icon(Art.icon(c), 23.dp); Label("${m.save.has(c)}", 16.sp, bold = true, modifier = Modifier.padding(end = 4.dp)) }
}

/** The mission with its bar; the whole of it is a button. */
@Composable
private fun MissionChip(m: GameModel, pointed: Boolean) {
    val x = Missions.now(m.save) ?: return
    val done = Missions.done(m.save)
    val count = Missions.grown(m.save)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).background(if (done) Gold else Paper.copy(alpha = .94f)).border(3.dp, if (pointed) Pink else Color.Transparent, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button) { m.sheet = Sheet.Mission }.padding(10.dp, 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Art.icon(x.crop), 26.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(if (done) Texts.reward + "!" else "${Texts.mission}  $count/${x.amount}", 13.sp, bold = true, color = if (done) Color.White else Ink)
                Bar(count / x.amount.toFloat(), Modifier.width(96.dp).height(8.dp), if (done) Color.White else Leaf)
            }
        }
        if (pointed) Pointer(turn = 90f)
    }
}

@Composable
private fun Bar(part: Float, modifier: Modifier, color: Color = Leaf) = Box(modifier.clip(CircleShape).background(Color(0xFFEDE4E9))) { Box(Modifier.fillMaxHeight().fillMaxWidth(part.coerceIn(0f, 1f)).clip(CircleShape).background(color)) }

/** The only way to study from the farm: what exactly — the course knows. The rest is at school. */
@Composable
private fun RowScope.StudyButton(m: GameModel, target: Target?, task: Task) = Pointed(target == Target.STUDY, Modifier.weight(1.8f)) {
    Candy({ m.study(task) }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label(Texts.study, 19.sp, bold = true, color = Color.White)
            Text(Texts.task(task), color = Color.White.copy(alpha = .92f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RowScope.WorkButtons(m: GameModel, target: Target?, clock: Long) {
    Pointed(target == Target.RAIN, Modifier.weight(1f)) {
        Candy({ m.rain() }, Modifier, Sky, SkyDark, enabled = m.save.koto >= Balance.RAIN_KOTO && Farm.growing(m.save, clock) > 0) {
            Icon(Art.rainIcon, 24.dp); Label("${Balance.RAIN_KOTO}", 17.sp, bold = true, color = Color.White); Icon(Art.kotoIcon, 18.dp)
        }
    }
    val ready = m.save.orders.count { Orders.ready(m.save, it, clock) }
    Pointed(target == Target.ORDERS, Modifier.weight(1f)) {
        Candy({ m.sheet = Sheet.Orders }, Modifier, Gold, GoldDark) {
            Icon(Art.boardIcon, 24.dp); Label(Texts.orders, 16.sp, bold = true, color = Color.White)
            if (ready > 0) Box(Modifier.size(22.dp).clip(CircleShape).background(Pink), Alignment.Center) { Label("$ready", 13.sp, bold = true, color = Color.White) }
        }
    }
}

/** A button with the lesson's arrow over it; the arrow takes no place of its own. */
@Composable
private fun Pointed(on: Boolean, modifier: Modifier, content: @Composable () -> Unit) = Box(modifier, contentAlignment = Alignment.TopCenter) {
    content()
    if (on) Pointer(Modifier.offset(y = (-36).dp))
}

@Composable
private fun HintCard(m: GameModel, clock: Long, task: Task) = Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Paper.copy(alpha = .95f)).padding(8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val hint = Farm.hint(m.save, clock)
    Face(Person.GRANNY, happy = hint in setOf(Farm.Hint.HARVEST, Farm.Hint.MISSION, Farm.Hint.ORDER, Farm.Hint.OPEN), size = 52.dp, back = Color(0xFFEDE4F5))
    Label(Texts.hint(hint, task), 15.sp, modifier = Modifier.weight(1f))
}

@Composable
private fun StepCard(m: GameModel, step: Tutorial.Step, clock: Long) = Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Paper).padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (s in Tutorial.Step.entries) Box(Modifier.size(if (s == step) 18.dp else 8.dp, 8.dp).clip(CircleShape).background(if (s == step) Pink else if (s < step) Leaf else Grey))
        Spacer(Modifier.weight(1f))
        Label(Texts.skipLesson, 13.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { m.skipLesson() }.padding(8.dp, 4.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Face(Person.GRANNY, happy = step.note, size = 60.dp, back = Color(0xFFEDE4F5))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(Texts.stepTitle(step), 17.sp, bold = true, modifier = Modifier.weight(1f, fill = false))
                if (step.reward > 0 && step.ordinal >= m.save.tutorialPaid) { Label("+${step.reward}", 15.sp, bold = true, color = Pink); Icon(Art.kotoIcon, 18.dp) }
            }
            Label(Texts.stepText(step), 14.sp)
            Texts.stepLive(step, m.save, clock)?.let { Label(it, 14.sp, bold = true, color = LeafDark) }
        }
    }
    if (step.note) Candy({ m.understood() }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.understood, 16.sp, bold = true, color = Color.White) }
}

@Composable
private fun FarmCanvas(m: GameModel, fit: Fit, size: Size, camera: Camera, news: Boolean) {
    val measurer = rememberTextMeasurer()
    val floatStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color.White, shadow = Shadow(Ink, Offset(0f, 2f), 6f))
    // the clock of the wind; about 30 frames a second is enough
    var ms by remember { mutableLongStateOf(0L) }
    val from = remember { System.currentTimeMillis() % 1_800_000 }   // the road lives on while the player is at the cards
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { t -> if (t - start - ms >= 30) ms = t - start }
    }

    /** Is something of the picture under the finger? */
    fun on(p: Offset, what: (Float, Float) -> Boolean): Boolean { val k = fit.scale * camera.zoom; return what((p.x - fit.x - camera.shift.x) / k, (p.y - fit.y - camera.shift.y) / k) }
    val roof by animateFloatAsState(if (m.inside) 1f else 0f, tween(450))
    fun squareAt(p: Offset): Int? {
        val k = fit.scale * camera.zoom
        val (u, v) = FarmScene.squareAt((p.x - fit.x - camera.shift.x) / k, (p.y - fit.y - camera.shift.y) / k) ?: return null
        return Field.index(u, v)
    }

    Canvas(
        Modifier.fillMaxSize().pointerInput(fit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val verb = squareAt(down.position)?.let { m.verbAt(it) }
                var working = false
                var moving = false
                var last = down.position
                while (true) {
                    val e = awaitPointerEvent()
                    val fingers = e.changes.filter { it.pressed }
                    if (fingers.isEmpty()) {
                        if (!working && !moving) {
                            val i = squareAt(down.position)
                            if (if (i == null) on(down.position, FarmScene::isHouse) else Field.isHouse(i)) m.inside = !m.inside
                            else {
                                m.inside = false
                                if (i == null) { if (on(down.position, FarmScene::isSchool)) m.openSchool() else if (on(down.position, FarmScene::isLibrary)) m.openLibrary() } else if (verb != null) m.work(i, verb) else m.look(i)
                            }
                        }
                        break
                    }
                    if (!working && !moving) {
                        if (fingers.size > 1) moving = true
                        else if ((fingers[0].position - down.position).getDistance() > viewConfiguration.touchSlop) { if (verb != null) working = true else moving = true }
                    }
                    if (working) {
                        // a quick finger jumps over squares: go along its way in small steps
                        val to = fingers[0].position
                        val steps = ceil((to - last).getDistance() / 12f).toInt().coerceAtLeast(1)
                        for (n in 0..steps) squareAt(last + (to - last) * (n / steps.toFloat()))?.let { m.work(it, verb!!) }
                        last = to
                    }
                    if (moving) {
                        val centre = e.calculateCentroid(useCurrent = false)
                        if (centre != Offset.Unspecified) camera.move(centre, e.calculatePan(), e.calculateZoom(), fit, size)
                    }
                    e.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        }
    ) {
        val seconds = (from + ms) / 1000f
        val now = System.currentTimeMillis()
        drawRect(Color(Village.GRASS or 0xFF000000.toInt()))
        val k = fit.scale * camera.zoom
        val x = fit.x + camera.shift.x
        val y = fit.y + camera.shift.y
        val trip = ((now - m.left) / 1000f).takeIf { it in 0f..FarmScene.TRIP }
        for (p in FarmScene.build(m.save, now, seconds, View(-x / k, -y / k, (size.width - x) / k, (size.height - y) / k), trip, news, roof)) sprite(p.sprite, x + p.x * k, y + p.y * k, k * p.scale, p.lean, p.alpha)
        // the lesson's arrow over a square
        Tutorial.square(m.save, Tutorial.target(m.save, now), now)?.let { i ->
            val u = i % Field.SIZE + .5f; val v = i / Field.SIZE + .5f
            sprite(Art.arrow, x + Iso.x(u, v) * k, y + Iso.y(u, v, 34f + 5f * sin(seconds * 6f)) * k, k * 1.5f)
        }
        for (f in m.floaters) {
            val t = (now - f.born) / GameModel.FLOAT_MS.toFloat()
            if (t !in 0f..1f) continue
            val text = measurer.measure(f.text, floatStyle)
            drawText(text, alpha = (2 - 2 * t).coerceAtMost(1f), topLeft = Offset(x + Iso.x(f.u, f.v) * k - text.size.width / 2, y + Iso.y(f.u, f.v, 30f + 26f * t) * k - text.size.height / 2))
        }
    }
}

/** A card at the bottom over the dimmed farm. */
@Composable
private fun Panel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x66403048)).clickable(interactionSource = null, indication = null, onClick = onDismiss), Alignment.BottomCenter,
) {
    Column(
        Modifier.safeDrawingPadding().padding(12.dp).widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Paper)
            .clickable(interactionSource = null, indication = null) {}.verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
}

@Composable
private fun Title(m: GameModel, text: String, article: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Label(text, 21.sp, bold = true)
    Box(Modifier.size(32.dp).clip(CircleShape).background(PinkSoft).clickable { m.openHelp(article) }, Alignment.Center) { Label("?", 17.sp, bold = true, color = Pink) }
}

@Composable
private fun Quiet(text: String, onClick: () -> Unit) = Label(text, 16.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(16.dp, 8.dp))

@Composable
private fun Price(n: Int, icon: Sprite, sign: String = "") { Label("$sign$n", 19.sp, bold = true, color = Color.White); Icon(icon, 23.dp) }

/** Land not bought yet. */
@Composable
private fun LandPanel(m: GameModel, i: Int) = Panel({ m.sheet = null }) {
    val koto = Balance.landKoto(m.save.bought)
    val coins = Balance.landCoins(m.save.bought)
    Title(m, Texts.landTitle, "land")
    Label(Texts.landNote, 15.sp, color = InkSoft, align = TextAlign.Center)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.buy(i, true) }, Modifier.weight(1f), enabled = m.save.koto >= koto) { Price(koto, Art.kotoIcon) }
        Candy({ m.buy(i, false) }, Modifier.weight(1f), Gold, GoldDark, enabled = m.save.coins >= coins) { Price(coins, Art.coinIcon) }
    }
    Quiet(Texts.notNow) { m.sheet = null }
}

/** Our land with nothing on it: what to build. */
@Composable
private fun BuildPanel(m: GameModel, i: Int) = Panel({ m.sheet = null }) {
    Title(m, Texts.buildTitle, "land")
    Label(Texts.buildNote, 15.sp, color = InkSoft, align = TextAlign.Center)
    val known = Farm.known(m.save)
    for (c in Crop.entries) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c in known) LeafSoft else Color(0xFFF3EDF1)).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Art.icon(c), 34.dp, Modifier.alpha(if (c in known) 1f else .35f))
        Column(Modifier.weight(1f)) {
            Label(c.ru.bed, 17.sp, bold = true, color = if (c in known) Ink else InkSoft)
            Label(if (c in known) Texts.cropNote(c) else Missions.all.first { it.opens == c }.let { Texts.opensAfter(it) }, 13.sp, color = InkSoft)
        }
        if (c in known) Candy({ m.build(i, c) }, Modifier.width(96.dp), Gold, GoldDark, enabled = m.save.coins >= c.bed) { Price(c.bed, Art.coinIcon) }
    }
    Quiet(Texts.notNow) { m.sheet = null }
}

/** A bed: how long to wait, and the way to be rid of it. */
@Composable
private fun BedPanel(m: GameModel, i: Int, clock: Long) = Panel({ m.sheet = null }) {
    val plot = m.save.plots[i]
    val c = plot.bed ?: return@Panel
    val last = m.save.plots.count { it.bed != null } == 1
    Title(m, c.ru.bed, "rice")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Art.icon(c), 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { Label(Texts.ripeIn(Farm.msLeft(plot, clock)), 17.sp, bold = true); Bar(Farm.growth(plot, clock), Modifier.fillMaxWidth().height(12.dp)) }
    }
    Label(if (last) Texts.lastBed else Texts.sellNote, 14.sp, color = InkSoft, align = TextAlign.Center)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.sheet = null }, Modifier.weight(.75f), Leaf, LeafDark) { Label(Texts.close, 16.sp, bold = true, color = Color.White) }
        if (!last) Candy({ m.sellBed(i) }, Modifier.weight(1.25f), Gold, GoldDark) { Label(Texts.sellBed, 15.sp, bold = true, color = Color.White); Price(Balance.bedBack(c), Art.coinIcon, "+") }
    }
}

@Composable
private fun OrdersPanel(m: GameModel, clock: Long) = Panel({ m.sheet = null }) {
    Title(m, Texts.orders, "orders")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(Texts.barn, 14.sp, color = InkSoft)
        for (c in Farm.known(m.save)) { Icon(Art.icon(c), 22.dp); Label("${m.save.has(c)}", 16.sp, bold = true, modifier = Modifier.padding(end = 4.dp)) }
    }
    m.save.orders.forEachIndexed { n, o ->
        if (o.from > clock) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF3EDF1)).padding(16.dp), Alignment.Center) { Label(Texts.orderIn(o.from - clock), 15.sp, color = InkSoft) }
        else OrderCard(m, n, o, Orders.ready(m.save, o, clock))
    }
    Quiet(Texts.close) { m.sheet = null }
}

@Composable
private fun OrderCard(m: GameModel, n: Int, o: Order, ready: Boolean) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (ready) LeafSoft else Color(0xFFFFF3DF)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val (who, why) = Texts.customer(o.who)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(who, 17.sp, bold = true, modifier = Modifier.weight(1f)); Label("+${o.coins}", 18.sp, bold = true, color = GoldDark); Icon(Art.coinIcon, 22.dp)
    }
    Label(why, 13.sp, color = InkSoft)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((c, k) in o.goods) { Icon(Art.icon(c), 24.dp); Label("${m.save.has(c).coerceAtMost(k)}/$k", 16.sp, bold = true, color = if (m.save.has(c) >= k) LeafDark else Red, modifier = Modifier.padding(end = 4.dp)) }
        Spacer(Modifier.weight(1f))
        Label(Texts.another, 14.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { m.refuse(n) }.padding(10.dp, 8.dp))
    }
    if (ready) Candy({ m.deliver(n) }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.deliver, 17.sp, bold = true, color = Color.White) }
}

@Composable
private fun MissionPanel(m: GameModel) = Panel({ m.sheet = null }) {
    val x = Missions.now(m.save)
    if (x == null) { Label(Texts.missionsOver, 21.sp, bold = true); Quiet(Texts.close) { m.sheet = null }; return@Panel }
    val done = Missions.done(m.save)
    Title(m, Texts.missionTitle(x), "missions")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Face(Person.GRANNY, happy = done, size = 64.dp, back = Color(0xFFEDE4F5))
        Label(Texts.missionText(x), 14.sp, modifier = Modifier.weight(1f))
    }
    Bar(Missions.grown(m.save) / x.amount.toFloat(), Modifier.fillMaxWidth().height(16.dp))
    Label(Texts.missionCount(Missions.grown(m.save), x.amount), 15.sp, bold = true)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("${Texts.reward}:", 15.sp, color = InkSoft); Label("+${x.coins}", 17.sp, bold = true); Icon(Art.coinIcon, 22.dp)
        x.opens?.let { Label(Texts.opens(it), 15.sp); Icon(Art.icon(it), 24.dp) }
    }
    if (done) Candy({ m.takeMission() }, Modifier.fillMaxWidth()) { Label(Texts.take, 18.sp, bold = true, color = Color.White) } else Quiet(Texts.close) { m.sheet = null }
}

/** Only in debug builds: to look at the game without waiting. */
@Composable
private fun TestPanel(m: GameModel) = Panel({ m.sheet = null }) {
    Label("Для проверки", 21.sp, bold = true)
    Candy({ m.testGift() }, Modifier.fillMaxWidth(), Gold, GoldDark) { Label("+50 лепестков, +500 монет, +50 урожая", color = Color.White, bold = true) }
    Candy({ m.testRipen() }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label("Всё созрело", color = Color.White, bold = true) }
    Candy({ m.testDue() }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label("Все слова и буквы пора повторить", color = Color.White, bold = true) }
    Candy({ m.testLessons() }, Modifier.fillMaxWidth(), Color(0xFF9B7FC4), Color(0xFF7A60A3)) { Label("Все уроки пройдены / не пройдены", color = Color.White, bold = true) }
}
