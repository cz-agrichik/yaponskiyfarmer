package angr.yaponskiyfarmer.core.art

import angr.yaponskiyfarmer.core.game.Field
import angr.yaponskiyfarmer.core.game.Save
import kotlin.math.min

/** How the farm sits on a screen: a picture's point (px, py) is at (x + px · scale, y + py · scale). */
class Fit(val x: Float, val y: Float, val scale: Float) {
    /** This fit with the camera closer: by [zoom] times, and the picture's point ([px], [py]) at ([toX], [toY]) of the screen. */
    fun closer(zoom: Float, px: Float, py: Float, toX: Float, toY: Float) = Fit(toX - px * scale * zoom, toY - py * scale * zoom, scale * zoom)

    companion object {
        /** The whole farm. [top], [bottom] — taken by the panels. */
        fun of(w: Float, h: Float, top: Float, bottom: Float): Fit {
            val free = (h - top - bottom).coerceAtLeast(1f)
            val scale = min(w * .985f / (FarmScene.RIGHT - FarmScene.LEFT), free / (FarmScene.BOTTOM - FarmScene.TOP))
            val y = top + (free - (FarmScene.BOTTOM - FarmScene.TOP) * scale) / 2 - FarmScene.TOP * scale
            return Fit(w / 2, y, scale)
        }

        /** Where the camera begins: near the land the player has, so that the rice is large enough for a finger. The more land, the farther. */
        fun start(s: Save, w: Float, h: Float, top: Float, bottom: Float): Fit {
            val whole = of(w, h, top, bottom)
            val land = s.plots.indices.filter { s.plots[it].open }.map { it % Field.SIZE to it / Field.SIZE }
            if (land.isEmpty()) return whole
            val left = land.minOf { (u, v) -> Iso.x(u.toFloat(), v + 1f) }; val right = land.maxOf { (u, v) -> Iso.x(u + 1f, v.toFloat()) }
            val up = land.minOf { (u, v) -> Iso.y(u.toFloat(), v.toFloat()) } - 24; val down = land.maxOf { (u, v) -> Iso.y(u + 1f, v + 1f) }
            val free = (h - top - bottom).coerceAtLeast(1f)
            val zoom = (min(w * .9f / (right - left), free * .9f / (down - up)) / whole.scale).coerceIn(1f, CLOSE)
            // from the player's land — to the middle of the whole farm as the camera goes up
            val near = (zoom - 1) / (CLOSE - 1)
            val x = (left + right) / 2 * near; val y = (up + down) / 2 * near + (FarmScene.TOP + FarmScene.BOTTOM) / 2 * (1 - near)
            return whole.closer(zoom, x, y, w / 2, top + free / 2)
        }
        /** How much closer than the whole farm the camera may begin. */
        const val CLOSE = 1.6f
    }
}
