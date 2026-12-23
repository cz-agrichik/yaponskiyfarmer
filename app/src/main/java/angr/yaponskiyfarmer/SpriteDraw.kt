package angr.yaponskiyfarmer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import angr.yaponskiyfarmer.core.art.Seg
import angr.yaponskiyfarmer.core.art.Sprite
import java.util.WeakHashMap

/** A picture from core, ready for Compose. When real pictures come, this is the place to draw an image instead of the paths. */
private class Inked(val path: Path, val color: Color, val stroke: Stroke?)

private val inked = WeakHashMap<Sprite, List<Inked>>()

private fun ink(s: Sprite): List<Inked> = inked.getOrPut(s) {
    s.ops.map { op ->
        val p = Path()
        for (seg in op.path) when (seg) {
            is Seg.Move -> p.moveTo(seg.x, seg.y)
            is Seg.Line -> p.lineTo(seg.x, seg.y)
            is Seg.Quad -> p.quadraticTo(seg.x1, seg.y1, seg.x, seg.y)
            is Seg.Cubic -> p.cubicTo(seg.x1, seg.y1, seg.x2, seg.y2, seg.x, seg.y)
            Seg.Close -> p.close()
        }
        Inked(p, Color(op.color), if (op.stroke > 0f) Stroke(op.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) else null)
    }
}

/** Draws [s] with its (0, 0) at (x, y). */
fun DrawScope.sprite(s: Sprite, x: Float = 0f, y: Float = 0f, scale: Float = 1f, lean: Float = 0f, alpha: Float = 1f) {
    withTransform({
        translate(x, y)
        scale(scale, scale, Offset.Zero)
        if (lean != 0f) transform(Matrix().also { it.values[Matrix.SkewX] = lean })
    }) {
        for (i in ink(s)) if (i.stroke != null) drawPath(i.path, i.color, alpha, i.stroke) else drawPath(i.path, i.color, alpha)
    }
}

/** A sign from Art, drawn for a 24 × 24 square around its (0, 0). */
@Composable
fun Icon(s: Sprite, size: Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size)) { sprite(s, this.size.width / 2, this.size.height / 2, this.size.width / 24f) }
