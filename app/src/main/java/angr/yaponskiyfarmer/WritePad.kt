package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import angr.yaponskiyfarmer.core.write.Pt
import angr.yaponskiyfarmer.core.write.Shape
import angr.yaponskiyfarmer.core.write.Stroke
import kotlin.math.hypot
import androidx.compose.ui.graphics.drawscope.Stroke as Pen

private val Model = Color(0xFFE6DCE4)
private val PadPaper = Color(0xFFFFFDF8)

/** What is drawn on the pad: the finished strokes and the one under the finger. */
class Drawing {
    val strokes = mutableStateListOf<Stroke>()
    var now by mutableStateOf<Stroke>(emptyList())
    fun clear() { strokes.clear(); now = emptyList() }
    fun undo() { if (strokes.isNotEmpty()) strokes.removeAt(strokes.size - 1) }
}

private fun DrawScope.ink(line: Stroke, color: Color, width: Float, part: Float = 1f) {
    if (line.isEmpty()) return
    val pen = size.width * width
    fun at(p: Pt) = Offset(p.x * size.width, p.y * size.height)
    if (line.size == 1) { drawCircle(color, pen / 2, at(line[0])); return }
    val lengths = FloatArray(line.size)
    for (i in 1 until line.size) lengths[i] = lengths[i - 1] + hypot(line[i].x - line[i - 1].x, line[i].y - line[i - 1].y)
    val end = lengths.last() * part
    val path = Path()
    at(line[0]).let { path.moveTo(it.x, it.y) }
    for (i in 1 until line.size) {
        if (lengths[i] <= end) at(line[i]).let { path.lineTo(it.x, it.y) }
        else {
            val t = ((end - lengths[i - 1]) / (lengths[i] - lengths[i - 1]).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
            at(Pt(line[i - 1].x + (line[i].x - line[i - 1].x) * t, line[i - 1].y + (line[i].y - line[i - 1].y) * t)).let { path.lineTo(it.x, it.y) }
            break
        }
    }
    drawPath(path, color, style = Pen(pen, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The practice paper: a square with a dashed cross. */
private fun DrawScope.paper() {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
    val c = Color(0xFFF1D9E0)
    drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.5.dp.toPx(), pathEffect = dash)
    drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = dash)
}

private fun length(s: Stroke) = s.zipWithNext().sumOf { (a, b) -> hypot(a.x - b.x, a.y - b.y).toDouble() }.toFloat()

/** The sign writes itself, stroke after stroke, again and again. [from] — begin with this stroke, [only] — show just it over the grey sign. */
@Composable
fun StrokeMovie(shape: Shape, modifier: Modifier = Modifier, color: Color = Ink) {
    var ms by remember(shape) { mutableLongStateOf(0L) }
    LaunchedEffect(shape) { val start = withFrameMillis { it }; while (true) withFrameMillis { ms = it - start } }
    val times = remember(shape) { shape.strokes.map { 260f + 900f * length(it) } }
    val whole = times.sum() + GAP * times.size + 1400f
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(PadPaper).border(2.dp, PinkSoft, RoundedCornerShape(24.dp))) {
        paper()
        shape.strokes.forEach { ink(it, Model, .075f) }
        var t = ms % whole
        for ((i, s) in shape.strokes.withIndex()) {
            if (t <= 0) break
            val part = (t / times[i]).coerceAtMost(1f)
            ink(s, if (part < 1f) Pink else color, .075f, part)
            t -= times[i] + GAP
        }
    }
}
private const val GAP = 220f

/**
 * The pad to write on with a finger. [model] — the grey sign to go over, with [passed] strokes done and the next one showing the way;
 * [answer] — the right sign shown under what was drawn. [onStroke] gets every finished stroke.
 */
@Composable
fun WritePad(drawing: Drawing, modifier: Modifier = Modifier, enabled: Boolean = true, model: Shape? = null, passed: Int = 0, answer: Shape? = null, tint: Color = Ink, onStroke: (Stroke) -> Unit = {}) {
    val done by rememberUpdatedState(onStroke)
    var ms by remember { mutableLongStateOf(0L) }
    if (model != null && passed < model.strokes.size) LaunchedEffect(model, passed) { val start = withFrameMillis { it }; while (true) withFrameMillis { ms = it - start } }
    Canvas(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(PadPaper).border(2.dp, if (enabled) Pink.copy(alpha = .5f) else PinkSoft, RoundedCornerShape(24.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()   // the page under the pad must not scroll
                    fun pt(o: Offset) = Pt((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
                    val line = ArrayList<Pt>()
                    line += pt(down.position)
                    drawing.now = line.toList()
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        for (h in c.historical) line += pt(h.position)
                        line += pt(c.position)
                        c.consume()
                        if (!c.pressed) break
                        drawing.now = line.toList()
                    }
                    drawing.now = emptyList()
                    drawing.strokes += line
                    done(line)
                }
            }
    ) {
        paper()
        model?.let { m ->
            m.strokes.forEachIndexed { i, s -> ink(s, if (i < passed) Ink else Model, .075f) }
            m.strokes.getOrNull(passed)?.let { s ->
                val run = 420f + 900f * length(s)
                val t = (ms % (run + 700f)) / run
                ink(s, Pink.copy(alpha = .45f), .045f, t.coerceIn(0f, 1f))
                drawCircle(Pink, size.width * .032f, Offset(s[0].x * size.width, s[0].y * size.height))
            }
        }
        answer?.strokes?.forEach { ink(it, Leaf.copy(alpha = .45f), .075f) }
        // over the model the finger's trace is thin: what counts is the stroke that lights up
        if (model == null) drawing.strokes.forEach { ink(it, tint, .055f) }
        ink(drawing.now, if (model == null) tint else PinkDark, .05f)
    }
}
