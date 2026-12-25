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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import angr.yaponskiyfarmer.core.write.Pt
import angr.yaponskiyfarmer.core.write.Shape
import angr.yaponskiyfarmer.core.write.Stroke
import angr.yaponskiyfarmer.core.write.Writing
import angr.yaponskiyfarmer.core.write.even
import angr.yaponskiyfarmer.core.write.length
import kotlin.math.hypot
import androidx.compose.ui.graphics.drawscope.Stroke as Pen

private val Model = Color(0xFFE6DCE4)
private val PadPaper = Color(0xFFFFFDF8)
/** The brush: the more strokes in a sign, the finer. */
private val Shape.pen: Float get() = if (sign < '一') .075f else (.082f - .0032f * strokes.size).coerceIn(.036f, .07f)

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

/** The sign writes itself, stroke after stroke, again and again. */
@Composable
fun StrokeMovie(shape: Shape, modifier: Modifier = Modifier, color: Color = Ink) {
    var ms by remember(shape) { mutableLongStateOf(0L) }
    LaunchedEffect(shape) { val start = withFrameMillis { it }; while (true) withFrameMillis { ms = it - start } }
    // fourteen strokes at the pace of three would be a long film
    val pace = if (shape.strokes.size > 6) .75f else 1f
    val times = remember(shape) { shape.strokes.map { (260f + 900f * length(it)) * pace } }
    val whole = times.sum() + GAP * times.size + 1400f
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(PadPaper).border(2.dp, PinkSoft, RoundedCornerShape(24.dp))) {
        paper()
        shape.strokes.forEach { ink(it, Model, shape.pen) }
        var t = ms % whole
        for ((i, s) in shape.strokes.withIndex()) {
            if (t <= 0) break
            val part = (t / times[i]).coerceAtMost(1f)
            ink(s, if (part < 1f) Pink else color, shape.pen, part)
            t -= times[i] + GAP
        }
    }
}
private const val GAP = 220f

/** A stroke on its way: from under the finger into its place, or, refused, out of sight. */
private class Moving(val line: Stroke, val index: Int, val born: Long, val free: Boolean = false)
private const val SETTLE = 220f
private const val FADE = 700f
private const val POINTS = 40

/**
 * The pad to write on with a finger, a stroke at a time. A stroke that is taken turns at once into the model's own one, so the sign comes
 * out neat; one that isn't goes red and out (golden, if it was right and only came at a wrong time). [guide] — the grey sign lies under the finger and the next stroke shows the way;
 * without it the way is shown only when the stroke doesn't come out (Writing.show).
 */
@Composable
fun WritePad(writing: Writing, guide: Boolean, modifier: Modifier = Modifier, onChange: (Writing) -> Unit) {
    val state by rememberUpdatedState(writing)
    val change by rememberUpdatedState(onChange)
    val lines = writing.shape.strokes
    var under by remember { mutableStateOf<Stroke>(emptyList()) }
    var taken by remember { mutableStateOf<Moving?>(null) }
    var refused by remember { mutableStateOf<Moving?>(null) }
    // the clock is read only while drawing: the page itself isn't composed anew
    var ms by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { ms = it } }
    var turn by remember { mutableLongStateOf(0L) }
    LaunchedEffect(writing.passed, writing.show) { turn = withFrameMillis { it } }
    val open = !writing.over
    Canvas(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(PadPaper).border(2.dp, if (open) Pink.copy(alpha = .5f) else Leaf, RoundedCornerShape(24.dp))
            .pointerInput(open) {
                if (!open) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()   // the page under the pad must not scroll
                    fun pt(o: Offset) = Pt((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
                    val line = ArrayList<Pt>()
                    line += pt(down.position)
                    under = line.toList()
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        for (h in c.historical) line += pt(h.position)
                        line += pt(c.position)
                        c.consume()
                        if (!c.pressed) break
                        under = line.toList()
                    }
                    under = emptyList()
                    val was = state
                    val now = was.draw(line)
                    if (now === was) return@awaitEachGesture
                    val moving = Moving(even(line, POINTS), was.passed, ms, now.free)
                    if (now.passed > was.passed) { taken = moving; refused = null } else refused = moving
                    change(now)
                }
            }
    ) {
        paper()
        val pen = writing.shape.pen
        if (guide) lines.forEach { ink(it, Model, pen) }
        val move = taken?.takeIf { ms - it.born < SETTLE }
        for (i in 0 until writing.passed) {
            if (move == null || move.index != i) { ink(lines[i], Ink, pen); continue }
            val t = ((ms - move.born) / SETTLE).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
            val to = even(lines[i], POINTS)
            ink(List(POINTS) { k -> Pt(move.line[k].x + (to[k].x - move.line[k].x) * t, move.line[k].y + (to[k].y - move.line[k].y) * t) }, lerp(PinkDark, Ink, t), pen * (.73f + .27f * t))
        }
        if (guide || writing.show) lines.getOrNull(writing.passed)?.let { s ->
            if (!guide) ink(s, Model, pen)
            val run = 420f + 900f * length(s)
            val t = ((ms - turn).coerceAtLeast(0) % (run + 700f)) / run
            ink(s, Pink.copy(alpha = .45f), pen * .6f, t.coerceIn(0f, 1f))
            drawCircle(Pink, size.width * pen * .43f, Offset(s[0].x * size.width, s[0].y * size.height))
        }
        refused?.let { r -> val t = (ms - r.born) / FADE; if (t < 1f) ink(r.line, (if (r.free) Gold else Red).copy(alpha = (1.4f - 1.4f * t).coerceIn(0f, 1f)), pen * .73f) }
        ink(under, PinkDark, pen * .73f)
    }
}
