package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.FarmScene
import angr.yaponskiyfarmer.core.art.Fit
import angr.yaponskiyfarmer.core.art.Iso
import angr.yaponskiyfarmer.core.art.Person
import angr.yaponskiyfarmer.core.game.Balance
import angr.yaponskiyfarmer.core.game.Farm
import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Tutorial
import angr.yaponskiyfarmer.core.game.Tutorial.Target
import angr.yaponskiyfarmer.core.learn.Alphabet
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
    val bottom = with(density) { (bars.calculateBottomPadding() + (if (lesson != null) 262.dp else 176.dp) + if (wide) 0.dp else 58.dp).toPx() }
    val fit = remember(size, top, bottom) { Fit.of(size.width, size.height, top, bottom) }
    val camera = remember(size) { Camera() }

    FarmCanvas(m, fit, size, camera)

    // the seconds for the panels: the hint, «the rice is ripe»
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); m.tick(); delay(500) } }
    val clock = maxOf(now, m.save.plots.maxOf { it.sownAt ?: 0 })
    val target = Tutorial.target(m.save, clock)

    Column(Modifier.fillMaxSize().padding(bars).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(Art.kotoIcon, "${m.save.koto}", onClick = { m.openWords() })
            Pill(Art.riceIcon, "${m.save.rice}")
            Pill(Art.coinIcon, "${m.save.coins}")
            Spacer(Modifier.weight(1f))
            SideButton({ m.openHelp() }, target == Target.HELP) { Label("?", 24.sp, bold = true, color = Pink) }
        }
        Column(Modifier.align(Alignment.End).padding(top = 8.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SideButton({ m.openBooks() }, target == Target.BOOKS) { Icon(Art.bookIcon, 30.dp) }
            SideButton({ m.openWords() }, target == Target.WORDS) { Label("語", 21.sp, bold = true, color = Sky) }
            if (BuildConfig.DEBUG) SideButton({ m.testPanel = true }) { Label("тест", 12.sp, color = InkSoft) }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally)) {
            if (lesson != null) LessonCard(m, lesson, clock) else HintCard(m, clock)
            val onLearn = target == Target.KANA || target == Target.LEARN
            val onWork = target == Target.RAIN || target == Target.SELL
            // the arrow stands over its button; when the phone lies all four are in one row
            Spacer(Modifier.height(if (onLearn || (wide && onWork)) 34.dp else 10.dp))
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { LearnButtons(m, target); WorkButtons(m, target, clock) }
            else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { LearnButtons(m, target) }
                Spacer(Modifier.height(if (onWork) 34.dp else 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { WorkButtons(m, target, clock) }
            }
        }
    }

    m.buying?.let { i -> BuyPanel(m, i) }
    if (m.testPanel) TestPanel(m)
}

@Composable
private fun RowScope.LearnButtons(m: GameModel, target: Target?) {
    // in the lesson the button leads straight to the first two signs, later — to the table
    Pointed(target == Target.KANA, Modifier.weight(1f)) { Candy({ if (target == Target.KANA) m.startKana(Alphabet.HIRAGANA) else m.openAlphabet() }, Modifier, Leaf, LeafDark) { Label("あ", 19.sp, bold = true, color = Color.White); Label(Texts.alphabet, 17.sp, bold = true, color = Color.White) } }
    Pointed(target == Target.LEARN, Modifier.weight(1f)) { Candy({ m.startRound() }) { Label(Texts.learn, 17.sp, bold = true, color = Color.White) } }
}

@Composable
private fun RowScope.WorkButtons(m: GameModel, target: Target?, clock: Long) {
    Pointed(target == Target.RAIN, Modifier.weight(1f)) {
        Candy({ m.rain() }, Modifier, Sky, SkyDark, enabled = m.save.koto >= Balance.RAIN_KOTO && Farm.growing(m.save, clock) > 0) {
            Icon(Art.rainIcon, 24.dp); Label("${Balance.RAIN_KOTO}", 17.sp, bold = true, color = Color.White); Icon(Art.kotoIcon, 18.dp)
        }
    }
    Pointed(target == Target.SELL, Modifier.weight(1f)) {
        Candy({ m.sell() }, Modifier, Gold, GoldDark, enabled = m.save.rice > 0) {
            Label(if (m.save.rice > 0) "+${m.save.rice * Balance.RICE_PRICE}" else Texts.sell, if (m.save.rice > 0) 16.sp else 15.sp, bold = true, color = Color.White)
            if (m.save.rice > 0) Icon(Art.coinIcon, 22.dp)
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
private fun HintCard(m: GameModel, clock: Long) = Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Paper.copy(alpha = .95f)).padding(8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val hint = Farm.hint(m.save, clock)
    Face(Person.GRANNY, happy = hint == Farm.Hint.HARVEST || hint == Farm.Hint.OPEN, size = 52.dp, back = Color(0xFFEDE4F5))
    Label(Texts.hint(hint), 15.sp, modifier = Modifier.weight(1f))
}

@Composable
private fun LessonCard(m: GameModel, step: Tutorial.Step, clock: Long) = Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Paper).padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
private fun FarmCanvas(m: GameModel, fit: Fit, size: Size, camera: Camera) {
    val sky = remember(fit) { Art.backdrop(size.width, size.height, fit.horizon) }
    val measurer = rememberTextMeasurer()
    val floatStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color.White, shadow = Shadow(Ink, Offset(0f, 2f), 6f))
    // the clock of the wind; about 30 frames a second is enough
    var ms by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { t -> if (t - start - ms >= 30) ms = t - start }
    }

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
                        if (!working && !moving) squareAt(down.position)?.let { i -> if (verb != null) m.work(i, verb) else m.look(i) }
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
        val seconds = ms / 1000f
        val now = System.currentTimeMillis()
        sprite(sky)
        val k = fit.scale * camera.zoom
        val x = fit.x + camera.shift.x
        val y = fit.y + camera.shift.y
        for (p in FarmScene.build(m.save, now, seconds)) sprite(p.sprite, x + p.x * k, y + p.y * k, k * p.scale, p.lean)
        // the lesson's arrow over a square
        Tutorial.square(m.save, Tutorial.target(m.save, now), now)?.let { i ->
            val u = i % Field.SIZE + .5f; val v = i / Field.SIZE + .5f
            sprite(Art.arrow, x + Iso.x(u, v) * k, y + Iso.y(u, v, 34f + 5f * sin(seconds * 6f)) * k, k * 1.5f)
        }
        for (f in m.floaters) {
            val t = (now - f.born) / GameModel.FLOAT_MS.toFloat()
            if (t !in 0f..1f) continue
            val u = f.square % Field.SIZE + .5f; val v = f.square / Field.SIZE + .5f
            val text = measurer.measure(f.text, floatStyle)
            drawText(text, alpha = (2 - 2 * t).coerceAtMost(1f), topLeft = Offset(x + Iso.x(u, v) * k - text.size.width / 2, y + Iso.y(u, v, 30f + 26f * t) * k - text.size.height / 2))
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
            .clickable(interactionSource = null, indication = null) {}.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
}

@Composable
private fun BuyPanel(m: GameModel, i: Int) = Panel({ m.buying = null }) {
    val koto = Balance.plotKoto(m.save.bought)
    val coins = Balance.plotCoins(m.save.bought)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Label(Texts.buyTitle, 21.sp, bold = true)
        Box(Modifier.size(32.dp).clip(CircleShape).background(PinkSoft).clickable { m.openHelp("prices") }, Alignment.Center) { Label("?", 17.sp, bold = true, color = Pink) }
    }
    Label(Texts.buyNote, 15.sp, color = InkSoft)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Candy({ m.buy(i, true) }, Modifier.weight(1f), enabled = m.save.koto >= koto) { Label("$koto", 20.sp, bold = true, color = Color.White); Icon(Art.kotoIcon, 24.dp) }
        Candy({ m.buy(i, false) }, Modifier.weight(1f), Gold, GoldDark, enabled = m.save.coins >= coins) { Label("$coins", 20.sp, bold = true, color = Color.White); Icon(Art.coinIcon, 24.dp) }
    }
    Label(Texts.notNow, 16.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { m.buying = null }.padding(16.dp, 8.dp))
}

/** Only in debug builds: to look at the game without waiting. */
@Composable
private fun TestPanel(m: GameModel) = Panel({ m.testPanel = false }) {
    Label("Для проверки", 21.sp, bold = true)
    Candy({ m.testGift() }, Modifier.fillMaxWidth(), Gold, GoldDark) { Label("+50 лепестков, +500 монет", color = Color.White, bold = true) }
    Candy({ m.testRipen() }, Modifier.fillMaxWidth(), Leaf, LeafDark) { Label("Весь рис созрел", color = Color.White, bold = true) }
    Candy({ m.testDue() }, Modifier.fillMaxWidth(), Sky, SkyDark) { Label("Все слова пора повторить", color = Color.White, bold = true) }
    Candy({ m.testReset() }, Modifier.fillMaxWidth(), Red, Color(0xFFA83632)) { Label("Начать игру заново", color = Color.White, bold = true) }
}
