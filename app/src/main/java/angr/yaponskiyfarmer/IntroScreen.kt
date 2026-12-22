package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import angr.yaponskiyfarmer.core.art.Art
import angr.yaponskiyfarmer.core.art.IntroScene
import kotlin.math.min

/** The story's beginning: three pictures, then — the lesson or straight to the farm. Shown once. */
@Composable
fun IntroScreen(m: GameModel) = BoxWithConstraints(Modifier.fillMaxSize()) {
    var page by remember { mutableIntStateOf(0) }
    var ms by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { val start = withFrameMillis { it }; while (true) withFrameMillis { t -> if (t - start - ms >= 30) ms = t - start } }
    val (w, h) = with(LocalDensity.current) { maxWidth.toPx() to maxHeight.toPx() }
    val wide = maxWidth > maxHeight
    val sky = remember(w, h) { Art.backdrop(w, h, h * if (wide) .42f else .3f) }
    Canvas(Modifier.fillMaxSize()) {
        sprite(sky)
        // the picture — above the card, or to the left of it when the phone lies
        val room = if (wide) w * .5f else w
        val tall = if (wide) h else h * .58f
        val k = min(room / IntroScene.W, tall / IntroScene.H)
        for (p in IntroScene.build(page, ms / 1000f)) sprite(p.sprite, room / 2 + p.x * k, tall * .58f + p.y * k, k * p.scale, p.lean)
    }
    val text = Texts.intro[page]
    Column(
        Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).safeDrawingPadding().padding(14.dp).fillMaxWidth(if (wide) .5f else 1f).widthIn(max = 520.dp)
            .clip(RoundedCornerShape(28.dp)).background(Paper).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in 0 until IntroScene.PAGES) Box(Modifier.size(if (i == page) 20.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == page) Pink else Grey)) }
        Label(text.title, 25.sp, bold = true)
        Label(text.text, 17.sp, align = TextAlign.Center)
        if (page < IntroScene.PAGES - 1) Candy({ page++ }, Modifier.fillMaxWidth()) { Label(Texts.introNext, 19.sp, bold = true, color = Color.White) }
        else {
            Candy({ m.begin(true) }, Modifier.fillMaxWidth()) { Label(Texts.introLesson, 19.sp, bold = true, color = Color.White) }
            Label(Texts.introAlone, 16.sp, color = InkSoft, modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { m.begin(false) }.padding(16.dp, 8.dp))
        }
    }
}
