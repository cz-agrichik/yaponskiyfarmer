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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.FarmScene
import angr.yaponskiyfarmer.core.art.Fit
import angr.yaponskiyfarmer.core.art.Iso
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.art.Sprite
import angr.yaponskiyfarmer.core.art.TroubleScene
import angr.yaponskiyfarmer.core.art.View
import angr.yaponskiyfarmer.core.art.Village
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Chats
import angr.yaponskiyfarmer.core.game.Crop
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Look
import angr.yaponskiyfarmer.core.game.Missions
import angr.yaponskiyfarmer.core.game.Neighbour
import angr.yaponskiyfarmer.core.game.Neighbours
import angr.yaponskiyfarmer.core.game.Order
import angr.yaponskiyfarmer.core.game.Orders
import angr.yaponskiyfarmer.core.game.Save
import angr.yaponskiyfarmer.core.game.Seed
import angr.yaponskiyfarmer.core.game.Treats
import angr.yaponskiyfarmer.core.game.Trouble
import angr.yaponskiyfarmer.core.game.TroubleKind
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.game.Tutorial.Target
import angr.yaponskiyfarmer.core.game.Wish
import angr.yaponskiyfarmer.core.help.ru
import angr.yaponskiyfarmer.core.learn.Task
import angr.yaponskiyfarmer.core.school.Lessons
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sin

/** How the player moved the farm with two fingers: the scale and the shift of the farm's picture. Kept in the model: after the cards the farm is seen from the same place. */
class Camera(val size: Size, zoom: Float, shift: Offset) {
    var zoom by mutableFloatStateOf(zoom)
    var shift by mutableStateOf(shift)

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
    val camera = remember(size) {
        m.camera?.takeIf { it.size == size } ?: Fit.start(m.save, size.width, size.height, top, bottom).let { Camera(size, it.scale / fit.scale, Offset(it.x - fit.x, it.y - fit.y)) }.also { m.camera = it }
    }

    // the seconds for the panels: the hint, «the rice is ripe»
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val task = remember(m.save) { m.task() }
    FarmCanvas(m, fit, size, camera, news = remember(m.save.lessons, m.save.signs, m.save.words, m.save.kanji, m.save.plan) { Lessons.ready(m.save).isNotEmpty() })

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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { MissionChip(m, target == Target.MISSION); Barn(m); SeedChip(m) }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SideButton({ m.openSchool() }, target == Target.SCHOOL) { Icon(Art.schoolIcon, 32.dp) }
                SideButton({ m.openLibrary() }) { Icon(Art.bookIcon, 30.dp) }
                if (BuildConfig.DEBUG && !m.showcase) SideButton({ m.sheet = Sheet.Test }) { Label("тест", 12.sp, color = InkSoft) }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.widthIn(max = if (wide) 660.dp else 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally)) {
            val trouble = m.trouble?.takeIf { it.overAt == null }
            if (trouble != null) TroubleCard(trouble, clock) else if (lesson != null) StepCard(m, lesson, clock) else if (m.hand != null) SowCard(m) else HintCard(m, clock, task)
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
            Look.HOUSE, Look.BARE -> {}
            Look.CLOSED -> LandPanel(m, sheet.i)
            Look.GROWING, Look.RIPE -> BedPanel(m, sheet.i, clock)
        }
        Sheet.Seeds -> BagPanel(m, clock)
        Sheet.Shop -> ShopPanel(m, clock)
        is Sheet.Orders -> OrdersPanel(m, clock, sheet.friends)
        is Sheet.Friend -> Panel({ m.sheet = null }) { Title(m, Texts.neighbour(sheet.who), "neighbours"); NeighbourCard(m, sheet.who, clock)
            // whoever taps on her may well be after the orders
            if (sheet.who == Neighbour.NATSU) Candy({ m.sheet = Sheet.Orders(false) }, Modifier.fillMaxWidth(), Gold, GoldDark) { Label(Texts.townOrders, 17.sp, bold = true, color = Color.White) }
            Quiet(Texts.close) { m.sheet = null } }
        is Sheet.Chat -> ChatPanel(m, sheet.who)
        is Sheet.Level -> LevelPanel(m, sheet)
        Sheet.Mission -> MissionPanel(m)
        is Sheet.Choice -> TreatPanel(m, sheet.of)
        Sheet.Test -> TestPanel(m)
        null -> {}
    }
}

/** What lies in the barn: the crops known by now. */
@Composable
private fun Barn(m: GameModel) = Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Paper.copy(alpha = .94f)).padding(10.dp, 5.dp)) { Stock(m) }

/** What lies in the barn, four kinds in a row: all the crops in one line don't fit a phone. */
@Composable
private fun Stock(m: GameModel) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    for (row in Farm.known(m.save).chunked(4)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (c in row) { Icon(Art.icon(c), 23.dp); Label("${m.save.has(c)}", 16.sp, bold = true, modifier = Modifier.padding(end = 4.dp)) }
    }
}

/** The bag: how many seeds are in it — or what is in the hand now and how much of it. */
@Composable
private fun SeedChip(m: GameModel) = Row(
    Modifier.clip(RoundedCornerShape(18.dp)).background(if (m.hand != null) LeafSoft else Paper.copy(alpha = .94f)).border(3.dp, if (m.hand != null) Leaf else Color.Transparent, RoundedCornerShape(18.dp))
        .clickable(role = Role.Button) { m.sheet = Sheet.Seeds }.padding(10.dp, 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    Label(Texts.seeds, 14.sp, bold = true)
    val x = m.hand
    if (x != null) { SeedIcon(x, 24.dp); Label("${m.save.seeds(x)}", 16.sp, bold = true) } else Label("${m.save.bag.values.sum()}", 16.sp, bold = true)
}
/** The fine sort has a star over it. */
@Composable
private fun SeedIcon(x: Seed, size: Dp, modifier: Modifier = Modifier) = Box(modifier.size(size)) { Icon(Art.icon(x.crop), size); if (x.fine) Icon(Art.star, size * .6f, Modifier.align(Alignment.TopEnd)) }
@Composable
private fun SeedPrice(x: Seed, n: Int, size: TextUnit, color: Color) { Label("${(if (x.fine) x.koto else x.coins) * n}", size, bold = true, color = color); Icon(if (x.fine) Art.kotoIcon else Art.coinIcon, 19.dp) }

/** The mission with its bar; the whole of it is a button. When the crop is all there and something for the family isn't, it counts the petals for that. */
@Composable
private fun MissionChip(m: GameModel, pointed: Boolean) {
    val s = m.save
    val x = Missions.now(s)
    val treat = Treats.due(s).firstOrNull()?.takeIf { x == null || Missions.full(s) }
    if (x == null && treat == null) return
    val need = treat?.koto ?: x!!.amount; val have = if (treat != null) s.koto.coerceAtMost(need) else Missions.grown(s)
    val done = have >= need
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).background(if (done) Gold else Paper.copy(alpha = .94f)).border(3.dp, if (pointed) Pink else Color.Transparent, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button) { m.sheet = Sheet.Mission }.padding(10.dp, 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(if (treat != null) Art.kotoIcon else Art.icon(x!!.crop), 26.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(if (treat != null) "${Texts.savingFor(treat)}  $have/$need" else if (done) Texts.newCrop else "${Texts.mission}  $have/$need", 13.sp, bold = true, color = if (done) Color.White else Ink)
                Bar(have / need.toFloat(), Modifier.width(96.dp).height(8.dp), if (done) Color.White else if (treat != null) Pink else Leaf)
            }
        }
        if (pointed) Pointer(turn = 90f)
    }
}

@Composable
internal fun Bar(part: Float, modifier: Modifier, color: Color = Leaf) = Box(modifier.clip(CircleShape).background(Color(0xFFEDE4E9))) { Box(Modifier.fillMaxHeight().fillMaxWidth(part.coerceIn(0f, 1f)).clip(CircleShape).background(color)) }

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
        val wait = Farm.rainWait(m.save, clock)
        Candy({ m.rain() }, Modifier, Sky, SkyDark, enabled = wait == 0L && m.save.koto >= Balance.RAIN_KOTO && Farm.growing(m.save, clock) > 0) {
            Icon(Art.rainIcon, 24.dp)
            if (wait > 0) Label(Texts.clock(wait), 17.sp, bold = true, color = InkSoft) else { Label("${Balance.RAIN_KOTO}", 17.sp, bold = true, color = Color.White); Icon(Art.kotoIcon, 18.dp) }
        }
    }
    val money = m.save.orders.count { Orders.ready(m.save, it, clock) }
    val ready = money + m.save.asks.values.count { Orders.ready(m.save, it, clock) }
    Pointed(target == Target.ORDERS, Modifier.weight(1f)) {
        Candy({ m.sheet = Sheet.Orders(friends = money == 0 && ready > 0) }, Modifier, Gold, GoldDark) {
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
    Face(Person.GRANNY, happy = hint in setOf(Farm.Hint.HARVEST, Farm.Hint.MISSION, Farm.Hint.ORDER, Farm.Hint.TREAT, Farm.Hint.OPEN), size = 52.dp, back = Color(0xFFEDE4F5))
    Label(m.news ?: Texts.hint(hint, task, m.save), 15.sp, modifier = Modifier.weight(1f))
}

/** While there are seeds in the hand: what they are, how many are left, and the way to put them back. */
@Composable
private fun SowCard(m: GameModel) = Row(Modifier.clip(RoundedCornerShape(24.dp)).background(LeafSoft).border(3.dp, Leaf, RoundedCornerShape(24.dp)).padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val x = m.hand ?: return@Row
    SeedIcon(x, 40.dp)
    Label(Texts.sowing(x, m.save.seeds(x)), 15.sp, modifier = Modifier.weight(1f))
    Label(Texts.putAway, 15.sp, bold = true, color = LeafDark, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Paper).clickable(role = Role.Button) { m.putAway() }.padding(12.dp, 10.dp))
}

/** What to tap, and how much time is left for it. */
@Composable
private fun TroubleCard(t: Trouble, clock: Long) = Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xFFFFF0C9)).border(3.dp, Gold, RoundedCornerShape(24.dp)).padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Face(Person.GIRL, happy = false, size = 52.dp, back = Color(0xFFFFD9E3))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(Texts.trouble(t), 15.sp, bold = true)
        Bar(1f - (clock - t.from) / t.kind.lastsMs.toFloat(), Modifier.fillMaxWidth().height(8.dp), Gold)
    }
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
                // whoever jumps and flies is caught the moment the finger is down
                val k = fit.scale * camera.zoom
                val hit = m.trouble?.let { TroubleScene.at(it, (down.position.x - fit.x - camera.shift.x) / k, (down.position.y - fit.y - camera.shift.y) / k, System.currentTimeMillis()) }
                if (hit != null) {
                    m.tapTrouble(hit); down.consume()
                    do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                val ripe = squareAt(down.position)?.let { m.ripe(it) } == true
                // over the empty ones the finger sows — when there is something in the hand
                val bare = !ripe && m.hand != null && squareAt(down.position)?.let { m.bare(it) } == true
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
                                if (i == null) {
                                    val parked = System.currentTimeMillis() - m.left > FarmScene.TRIP * 1000
                                    var who: Neighbour? = null
                                    if (on(down.position) { a, b -> who = FarmScene.neighbourAt(a, b, parked); who != null }) m.sheet = Sheet.Friend(who!!)
                                    else if (on(down.position, FarmScene::isTruck)) { if (parked) m.sheet = Sheet.Orders(false) }
                                    else if (on(down.position, FarmScene::isSchool)) m.openSchool()
                                    else if (on(down.position, FarmScene::isLibrary)) m.openLibrary()
                                } else if (ripe) m.harvest(i) else if (m.bare(i)) m.sow(i) else m.look(i)
                            }
                        }
                        break
                    }
                    if (!working && !moving) {
                        if (fingers.size > 1) moving = true
                        else if ((fingers[0].position - down.position).getDistance() > viewConfiguration.touchSlop) { if (ripe || bare) working = true else moving = true }
                    }
                    if (working) {
                        // a quick finger jumps over squares: go along its way in small steps
                        val to = fingers[0].position
                        val steps = ceil((to - last).getDistance() / 12f).toInt().coerceAtLeast(1)
                        for (n in 0..steps) squareAt(last + (to - last) * (n / steps.toFloat()))?.let { if (ripe) m.harvest(it) else if (m.hand != null) m.sow(it) }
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
        for (p in FarmScene.build(m.save, now, seconds, View(-x / k, -y / k, (size.width - x) / k, (size.height - y) / k), trip, news, roof, m.trouble)) sprite(p.sprite, x + p.x * k, y + p.y * k, k * p.scale, p.lean, p.alpha)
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
internal fun Panel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x66403048)).clickable(interactionSource = null, indication = null, onClick = onDismiss), Alignment.BottomCenter,
) {
    Column(
        Modifier.safeDrawingPadding().padding(12.dp).widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Paper)
            .clickable(interactionSource = null, indication = null) {}.verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
}

@Composable
internal fun Title(m: GameModel, text: String, article: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Label(text, 21.sp, bold = true)
    Box(Modifier.size(32.dp).clip(CircleShape).background(PinkSoft).clickable { m.openHelp(article) }, Alignment.Center) { Label("?", 17.sp, bold = true, color = Pink) }
}

@Composable
internal fun Quiet(text: String, onClick: () -> Unit) = Label(text, 16.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(16.dp, 8.dp))

@Composable
private fun Price(n: Int, icon: Sprite, sign: String = "") { Label("$sign$n", 19.sp, bold = true, color = Color.White); Icon(icon, 23.dp) }

/** Land not bought yet. */
@Composable
private fun LandPanel(m: GameModel, i: Int) = Panel({ m.sheet = null }) {
    val koto = m.save.landKoto
    val coins = m.save.landCoins
    Title(m, Texts.landTitle, "land")
    Label(Texts.landNote, 15.sp, color = InkSoft, align = TextAlign.Center)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.buy(i, true) }, Modifier.weight(1f), enabled = m.save.koto >= koto) { Price(koto, Art.kotoIcon) }
        Candy({ m.buy(i, false) }, Modifier.weight(1f), Gold, GoldDark, enabled = m.save.coins >= coins) { Price(coins, Art.coinIcon) }
    }
    Quiet(Texts.notNow) { m.sheet = null }
}

/** What is in the bag: a tap takes it in the hand, and nothing more. */
@Composable
private fun BagPanel(m: GameModel, clock: Long) = Panel({ m.sheet = null }) {
    Title(m, Texts.bag, "rice")
    val bag = Farm.bag(m.save)
    Label(if (bag.isEmpty()) Texts.bagEmpty else Texts.bagNote, 15.sp, color = InkSoft, align = TextAlign.Center)
    for (x in bag) SeedRow(m, x, if (x.fine) 0 else Orders.lacks(m.save, x.crop, clock), Modifier.clickable(role = Role.Button) { m.take(x) }) { Label("${m.save.seeds(x)}", 22.sp, bold = true, color = LeafDark) }
    Candy({ m.sheet = Sheet.Shop }, Modifier.fillMaxWidth(), Gold, GoldDark) { Label(Texts.toShop, 18.sp, bold = true, color = Color.White) }
    Quiet(Texts.close) { m.sheet = null }
}

/** The shop: the plain seeds for coins, the fine sorts for petals. What is bought lies in the bag. */
@Composable
private fun ShopPanel(m: GameModel, clock: Long) = Panel({ m.sheet = null }) {
    Title(m, Texts.seedsTitle, "rice")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Icon(Art.coinIcon, 22.dp); Label("${m.save.coins}", 17.sp, bold = true); Spacer(Modifier.width(10.dp)); Icon(Art.kotoIcon, 22.dp); Label("${m.save.koto}", 17.sp, bold = true) }
    Label(Texts.seedsNote, 14.sp, color = InkSoft, align = TextAlign.Center)
    if (Farm.poor(m.save)) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFEDE4F5)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Face(Person.GRANNY, happy = true, size = 48.dp, back = Paper); Column { Label(Texts.handful, 16.sp, bold = true); Label(Texts.handfulNote, 13.sp, color = InkSoft) } }
        Candy({ m.handful() }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.takeHandful, 17.sp, bold = true, color = Color.White) }
    }
    val known = Farm.known(m.save)
    for (c in known) for (x in listOf(Seed(c), Seed(c, true))) if (!x.fine || c in Balance.FINE_CROPS) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (x.fine) Color(0xFFFFF0C9) else LeafSoft)) {
        val have = m.save.seeds(x)
        SeedRow(m, x, if (x.fine) 0 else Orders.lacks(m.save, c, clock, bag = true)) { if (have > 0) Label(Texts.inBag(have), 13.sp, bold = true, color = LeafDark) }
        Row(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in BY) Candy({ m.buySeeds(x, n) }, Modifier.weight(1f), if (x.fine) Pink else Gold, if (x.fine) PinkDark else GoldDark, enabled = Farm.buySeeds(m.save, x, n) != null) { Label("$n шт.", 15.sp, color = Color.White); SeedPrice(x, n, 17.sp, Color.White) }
        }
    }
    // what comes next, to have something to look forward to
    Crop.entries.firstOrNull { it !in known }?.let { c ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF3EDF1)).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Art.icon(c), 34.dp, Modifier.alpha(.35f))
            Column { Label(c.ru.what.replaceFirstChar { it.uppercase() }, 17.sp, bold = true, color = InkSoft); Label(Texts.opensAfter(Missions.all.first { it.opens == c }), 13.sp, color = InkSoft) }
        }
    }
    Candy({ m.sheet = Sheet.Seeds }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.toBag, 18.sp, bold = true, color = Color.White) }
    Quiet(Texts.close) { m.sheet = null }
}
/** So many seeds at once. */
private val BY = listOf(1, 5)

@Composable
private fun SeedRow(m: GameModel, x: Seed, lacks: Int, modifier: Modifier = Modifier, end: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (x.fine) Color(0xFFFFF0C9) else LeafSoft).border(3.dp, if (m.hand == x) Leaf else Color.Transparent, RoundedCornerShape(20.dp)).then(modifier).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    SeedIcon(x, 34.dp)
    Column(Modifier.weight(1f)) {
        Label(x.ru.replaceFirstChar { it.uppercase() }, 16.sp, bold = true)
        Label(if (x.fine) Texts.fineNote(x) else Texts.cropNote(x.crop, m.save), 13.sp, color = InkSoft)
        if (lacks > 0) Label(Texts.lacks(lacks), 13.sp, bold = true, color = GoldDark)
    }
    end()
}

/** What grows: how long to wait, and the way to be rid of it. */
@Composable
private fun BedPanel(m: GameModel, i: Int, clock: Long) = Panel({ m.sheet = null }) {
    val plot = m.save.plots[i]
    val x = plot.seed ?: return@Panel
    Title(m, if (x.fine) x.ru.replaceFirstChar { it.uppercase() } else x.crop.ru.bed, "rice")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SeedIcon(x, 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { Label(Texts.ripeIn(Farm.msLeft(m.save, plot, clock)), 17.sp, bold = true); Bar(Farm.growth(m.save, plot, clock), Modifier.fillMaxWidth().height(12.dp)); Label(Texts.gives(x), 14.sp, color = InkSoft) }
    }
    if (Farm.look(m.save, i, clock) == Look.GROWING) Hurry(m, Texts.hurry, Balance.hurryKoto(Farm.msLeft(m.save, plot, clock)), Modifier.fillMaxWidth()) { m.hurry(i) }
    Quiet(Texts.close) { m.sheet = null }
    Label(Texts.digNote, 13.sp, color = InkSoft, align = TextAlign.Center)
    Quiet(Texts.dig) { m.clear(i) }
}

@Composable
private fun OrdersPanel(m: GameModel, clock: Long, friends: Boolean) = Panel({ m.sheet = null }) {
    Title(m, Texts.orders, if (friends) "neighbours" else "orders")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Label(Texts.barn, 14.sp, color = InkSoft); Stock(m) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF3EDF1)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Tab(Texts.forMoney, m.save.orders.count { Orders.ready(m.save, it, clock) }, !friends) { m.sheet = Sheet.Orders(false) }
        Tab(Texts.forFriends, m.save.asks.values.count { Orders.ready(m.save, it, clock) }, friends) { m.sheet = Sheet.Orders(true) }
    }
    if (friends) for (n in Neighbour.entries) NeighbourCard(m, n, clock)
    else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Face(Person.NATSU, happy = true, size = 52.dp); Label(Texts.natsu, 14.sp, color = InkSoft, modifier = Modifier.weight(1f)); ChatButton(m, Neighbour.NATSU) }
        m.save.orders.forEachIndexed { n, o -> if (o.from > clock) Later(m, o.from - clock) { m.call(n) } else OrderCard(m, n, o, Orders.ready(m.save, o, clock)) }
    }
    Quiet(Texts.close) { m.sheet = null }
}
@Composable
private fun RowScope.Tab(text: String, ready: Int, on: Boolean, onClick: () -> Unit) = Row(
    Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(if (on) Paper else Color.Transparent).clickable(role = Role.Tab, onClick = onClick).padding(8.dp, 10.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
) {
    Label(text, 16.sp, bold = true, color = if (on) Ink else InkSoft)
    if (ready > 0) Box(Modifier.size(22.dp).clip(CircleShape).background(Pink), Alignment.Center) { Label("$ready", 13.sp, bold = true, color = Color.White) }
}
@Composable
private fun Later(m: GameModel, ms: Long, call: () -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF3EDF1)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Label(Texts.orderIn(ms), 15.sp, color = InkSoft); Hurry(m, Texts.callNow, Balance.callKoto(ms), onClick = call)
}

/** Petals instead of waiting. */
@Composable
private fun Hurry(m: GameModel, text: String, koto: Int, modifier: Modifier = Modifier, onClick: () -> Unit) = Candy(onClick, modifier, enabled = m.save.koto >= koto) { Label(text, 15.sp, bold = true, color = Color.White); Price(koto, Art.kotoIcon) }

/** To have a word; a dot — there is something they haven't told yet. */
@Composable
private fun ChatButton(m: GameModel, t: Neighbour) = Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Paper).border(2.dp, Pink.copy(alpha = .45f), RoundedCornerShape(14.dp)).clickable(role = Role.Button) { m.chat(t) }.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Label(Texts.chat, 14.sp, bold = true, color = PinkDark)
    if (Chats.fresh(m.save, t)) Box(Modifier.size(9.dp).clip(CircleShape).background(Pink))
}

/** A neighbour: how close they are, what it gives, and what they ask for now. */
@Composable
private fun NeighbourCard(m: GameModel, n: Neighbour, clock: Long) {
    val s = m.save
    val a = s.asks[n]
    val here = a != null && a.from <= clock
    val ready = here && Orders.ready(s, a, clock); val level = Neighbours.level(s, n); val next = Neighbours.next(s, n)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (ready) LeafSoft else PinkSoft).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Face(Person.of(n), happy = ready, size = 60.dp, back = Paper)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Label("${Texts.neighbour(n)}, ${Texts.neighbourIs(n)}", 15.sp, bold = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Label(Texts.friendship(level), 13.sp, bold = true, color = PinkDark); Spacer(Modifier.weight(1f))
                    if (next == null) Label(Texts.topLevel, 12.sp, color = InkSoft) else { Label("${Neighbours.hearts(s, n)} / $next", 13.sp, color = InkSoft); Icon(Art.heartIcon, 15.dp) }
                }
                Bar(Neighbours.part(s, n), Modifier.fillMaxWidth().height(7.dp), Pink)
            }
        }
        if (level > 0) Label(Texts.gift(n, level), 13.sp, bold = true, color = LeafDark)
        if (here) {
            Label("«${Texts.ask(n, a)}»", 14.sp)
            Goods(m, a) { m.refuse(n) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Label("+${a.coins}", 17.sp, bold = true, color = GoldDark); Icon(Art.coinIcon, 21.dp); Spacer(Modifier.width(8.dp)); Label("+${a.hearts}", 17.sp, bold = true, color = PinkDark); Icon(Art.heartIcon, 20.dp); Spacer(Modifier.weight(1f)); ChatButton(m, n) }
            if (ready) Candy({ m.deliver(n) }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.deliver, 17.sp, bold = true, color = Color.White) }
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Label(if (a == null) Texts.comes(n, s) else Texts.askIn(a.from - clock), 14.sp, color = InkSoft, modifier = Modifier.weight(1f)); ChatButton(m, n) }
        if (a != null && !here) Hurry(m, Texts.askNow, Balance.callKoto(a.from - clock), Modifier.fillMaxWidth()) { m.call(n) }
    }
}

/** A word with a neighbour: the questions, then the answer line by line. */
@Composable
private fun ChatPanel(m: GameModel, t: Neighbour) = Panel({ m.sheet = null }) {
    val told = m.told
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Face(Person.of(t), happy = told != null && told.second >= told.first.lines.size, size = 84.dp)
        Column { Label(Texts.neighbour(t), 21.sp, bold = true); Label(Texts.neighbourIs(t), 14.sp, color = InkSoft) }
    }
    if (told == null) {
        Label(Texts.chatAsk, 15.sp, color = InkSoft)
        for (c in Chats.open(m.save, t)) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PinkSoft).clickable(role = Role.Button) { m.ask(c) }.padding(14.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(c.question, 16.sp, modifier = Modifier.weight(1f)); if (c.id !in m.save.heard) Box(Modifier.size(10.dp).clip(CircleShape).background(Pink))
        }
        Chats.later(m.save, t).let { if (it > 0) Label(Texts.chatLater(it), 13.sp, color = InkSoft, align = TextAlign.Center) }
        Quiet(Texts.bye) { m.sheet = null }
    } else {
        val (c, n) = told
        Bubble(c.question, true)
        for (l in c.lines.take(n)) Bubble(Texts.line(l.text, m.save), l.mine)
        val next = c.lines.getOrNull(n)
        Candy({ m.hear(told) }, Modifier.fillMaxWidth(), if (next?.mine == true) Pink else Leaf, if (next?.mine == true) PinkDark else LeafDark) { Label(if (next == null) Texts.chatMore else if (next.mine) Texts.line(next.text, m.save) else Texts.chatOn, 16.sp, bold = true, color = Color.White, align = TextAlign.Center) }
        Quiet(Texts.bye) { m.sheet = null }
    }
}
@Composable
private fun Bubble(text: String, mine: Boolean) = Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
    Label(text, 16.sp, modifier = Modifier.fillMaxWidth(.86f).wrapContentWidth(if (mine) Alignment.End else Alignment.Start).clip(RoundedCornerShape(18.dp)).background(if (mine) LeafSoft else PinkSoft).padding(14.dp, 10.dp))
}

/** What is asked for: how much of it is there already; and «another one, please». Three things may take two lines on a narrow phone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Goods(m: GameModel, o: Wish, refuse: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((c, k) in o.goods) Needed(Art.icon(c), m.save.has(c), k)
        if (o.koto > 0) Needed(Art.kotoIcon, m.save.koto, o.koto)
    }
    Label(Texts.another, 14.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = refuse).padding(10.dp, 8.dp))
}

/** What is asked for and how much of it there is. */
@Composable
internal fun Needed(icon: Sprite, has: Int, k: Int) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Icon(icon, 24.dp); Label("${has.coerceAtMost(k)}/$k", 16.sp, bold = true, color = if (has >= k) LeafDark else Red) }

/** A new level of friendship: what the neighbour says and what it gives for good. */
@Composable
private fun LevelPanel(m: GameModel, x: Sheet.Level) = Panel({ m.sheet = null }) {
    Face(Person.of(x.who), happy = true, size = 110.dp, back = PinkSoft)
    Label(Texts.levelTitle(x.who, x.level), 21.sp, bold = true, align = TextAlign.Center)
    Label("«${Texts.story(x.who, x.level)}»", 16.sp, align = TextAlign.Center)
    Label(Texts.gift(x.who, x.level), 16.sp, bold = true, color = LeafDark, align = TextAlign.Center)
    Candy({ m.sheet = null }, Modifier.fillMaxWidth()) { Label(Texts.thanks, 18.sp, bold = true, color = Color.White) }
}

@Composable
private fun OrderCard(m: GameModel, n: Int, o: Order, ready: Boolean) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (ready) LeafSoft else Color(0xFFFFF3DF)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val (who, why) = Texts.customer(o.who)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(who, 17.sp, bold = true, modifier = Modifier.weight(1f)); Label("+${o.coins}", 18.sp, bold = true, color = GoldDark); Icon(Art.coinIcon, 22.dp)
    }
    Label(why, 13.sp, color = InkSoft)
    Goods(m, o) { m.refuse(n) }
    if (ready) Candy({ m.deliver(n) }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label(Texts.deliver, 17.sp, bold = true, color = Color.White) }
}

/** Only in debug builds: to look at the game without waiting. */
@Composable
private fun TestPanel(m: GameModel) = Panel({ m.sheet = null }) {
    Label("Для проверки", 21.sp, bold = true)
    Candy({ m.testGift() }, Modifier.fillMaxWidth(), Gold, GoldDark) { Label("+250 лепестков, +500 монет, +50 урожая", color = Color.White, bold = true) }
    Candy({ m.testRipen() }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label("Всё созрело", color = Color.White, bold = true) }
    Candy({ m.testLearnt() }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label("Всё, что в игре, выучено", color = Color.White, bold = true) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((k, name) in listOf(TroubleKind.TANUKI to "Тануки", TroubleKind.CROWS to "Вороны", TroubleKind.LAUNDRY to "Бельё")) Candy({ m.trouble(k) }, Modifier.weight(1f), Gold, GoldDark) { Label(name, 14.sp, color = Color.White, bold = true) } }
    Candy({ m.testLessons() }, Modifier.fillMaxWidth(), Color(0xFF9B7FC4), Color(0xFF7A60A3)) { Label("Все уроки пройдены / не пройдены", color = Color.White, bold = true) }
    Candy({ m.testShowcase() }, Modifier.fillMaxWidth(), Color(0xFFD9719A), Color(0xFFB4517A)) { Label("Ферма для скриншотов (до перезапуска)", color = Color.White, bold = true) }
}
