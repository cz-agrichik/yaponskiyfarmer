package angr.yaponskiyfarmer.core.art

import kotlin.math.min

/** How the farm sits on a screen: a picture's point (px, py) is at (x + px · scale, y + py · scale). */
class Fit(val x: Float, val y: Float, val scale: Float, val horizon: Float) {
    companion object {
        /** [top], [bottom] — taken by the panels. */
        fun of(w: Float, h: Float, top: Float, bottom: Float): Fit {
            val free = (h - top - bottom).coerceAtLeast(1f)
            val scale = min(w * .985f / (FarmScene.RIGHT - FarmScene.LEFT), free / (FarmScene.BOTTOM - FarmScene.TOP))
            val y = top + (free - (FarmScene.BOTTOM - FarmScene.TOP) * scale) / 2 - FarmScene.TOP * scale
            return Fit(w / 2, y, scale, y - 26 * scale)
        }
    }
}
