package angr.yaponskiyfarmer.core.art

/** The classroom for a place [w] × [h] (in dp): where the blackboard is, where the teacher stands, and the picture itself. */
class Classroom(val w: Float, val h: Float) {
    private val teacher = (h * .38f).coerceIn(92f, 200f)
    /** The blackboard's green part: left, top, right, bottom. */
    val left = 18f
    val top = 16f
    val right = w - 18f
    val bottom = h - teacher - 4f
    /** The teacher: the middle, the scale; the feet are behind the desk. */
    val scale = teacher / (Teachers.BOTTOM - Teachers.TOP)
    val teacherX = (w * .3f).coerceAtMost(170f)
    val teacherY = h - 14f - Teachers.BOTTOM * scale

    /** Everything behind the teacher. */
    val back: Sprite = sprite {
        val floor = h - teacher * .42f
        fill(0xFFF1D6, "M0 0H${w}V${h}H0Z"); fill(0xE8C498, "M0 ${floor - 26}H${w}V${h}H0Z"); fill(0xD5A877, "M0 ${floor - 29}H${w}V${floor - 24}H0Z")
        for (i in 1..(w / 34).toInt()) stroke(0xDAB383, 1.4, "M${i * 34} ${floor - 24}V$h")
        // the window: the light and a branch of sakura
        val x = w * .66f; val y = bottom + 20; val ww = w * .27f; val wh = (floor - 38 - y).coerceAtLeast(0f)
        if (wh > 30) {
            fill(0xB98457, "M${x - 5} ${y - 5}H${x + ww + 5}V${y + wh + 5}H${x - 5}Z"); fill(0xBFE6F5, "M$x ${y}H${x + ww}V${y + wh}H${x}Z"); fill(0xA9D77C, "M$x ${y + wh * .72f}Q${x + ww * .4f} ${y + wh * .52f} ${x + ww} ${y + wh * .74f}V${y + wh}H${x}Z")
            stroke(0x8A5A4A, 2.6, "M${x + ww} ${y + wh * .14f}Q${x + ww * .7f} ${y + wh * .2f} ${x + ww * .42f} ${y + wh * .4f}")
            ellipses(0xFBB9CD, listOf(.92f to .16f, .78f to .26f, .66f to .2f, .56f to .36f, .42f to .42f).map { (a, b) -> floatArrayOf(x + ww * a, y + wh * b, 7f, 6f) })
            stroke(0xB98457, 4, "M${x + ww / 2} ${y}V${y + wh}M$x ${y + wh / 2}H${x + ww}")
        }
        // the blackboard
        fill(0xA9744A, "M${left - 8} ${top - 8}H${right + 8}V${bottom + 8}H${left - 8}Z"); fill(0x3E6E5C, "M$left ${top}H${right}V${bottom}H${left}Z")
        fill(0x47796A, "M$left ${top}H${left + (right - left) * .5f}L${left + (right - left) * .22f} ${bottom}H${left}Z", alpha = .5f)
        fill(0xC58F60, "M${left - 8} ${bottom + 5}H${right + 8}V${bottom + 11}H${left - 8}Z")
        for ((i, c) in listOf(0xFFFFFF, 0xFFE07A, 0xF7A9BC).withIndex()) fill(c, "M${right - 64 + i * 18} ${bottom + 1.5f}h12v4h-12Z")
    }
    /** The desk in front of the teacher. */
    val front: Sprite = sprite {
        fill(0xA9744A, "M0 ${h - 22}H${w}V${h}H0Z"); fill(0xC98F5E, "M0 ${h - 26}H${w}V${h - 17}H0Z")
        at(w * .86f, h - 25) { fill(0xE8536F, "M-26-1H10V-8H-26Z"); fill(0xFFF7E8, "M-24-2.6H10V-6.4H-24Z"); fill(0x62B4DC, "M-22-8H14V-15H-22Z"); fill(0xFFF7E8, "M-20-9.6H14V-13.4H-20Z") }
        at(w * .62f, h - 25) { fill(0xFFFFFF, "M-9-13H9Q8 0 3 0H-3Q-8 0-9-13Z"); fill(0x9CC97C, "M-8-13H8Q7-10 0-10Q-7-10-8-13Z"); stroke(0xDCE6EA, 1.4, "M-7-6H7") }
    }
}
