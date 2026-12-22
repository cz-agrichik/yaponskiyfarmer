package angr.yaponskiyfarmer.core.art

import kotlin.math.floor

/** The isometric view: squares (u → to the right and down, v → to the left and down) and the picture's points. A square is 80 × 40. */
object Iso {
    const val W = 40f
    const val H = 20f
    fun x(u: Float, v: Float) = (u - v) * W
    fun y(u: Float, v: Float, up: Float = 0f) = (u + v) * H - up
    fun p(u: Number, v: Number, up: Number = 0) = x(u.toFloat(), v.toFloat()) to y(u.toFloat(), v.toFloat(), up.toFloat())

    /** The square under a point of the picture. */
    fun square(x: Float, y: Float): Pair<Int, Int> = floor((x / W + y / H) / 2).toInt() to floor((y / H - x / W) / 2).toInt()
}
