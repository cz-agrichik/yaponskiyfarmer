package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.art.*
import angr.yaponskiyfarmer.core.game.*
import java.awt.*
import java.awt.geom.AffineTransform
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Draws the farm and the family into PNG files without a phone: Preview.main(folder). The app draws the same lists of paths. */
object Preview {
    private fun Graphics2D.draw(s: Sprite) {
        for (op in s.ops) {
            val p = Path2D.Float(Path2D.WIND_NON_ZERO)
            for (seg in op.path) when (seg) {
                is Seg.Move -> p.moveTo(seg.x, seg.y)
                is Seg.Line -> p.lineTo(seg.x, seg.y)
                is Seg.Quad -> p.quadTo(seg.x1, seg.y1, seg.x, seg.y)
                is Seg.Cubic -> p.curveTo(seg.x1, seg.y1, seg.x2, seg.y2, seg.x, seg.y)
                Seg.Close -> p.closePath()
            }
            color = Color(op.color, true)
            if (op.stroke > 0) { stroke = BasicStroke(op.stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); draw(p) } else fill(p)
        }
    }
    private fun Graphics2D.at(x: Float, y: Float, k: Float, lean: Float = 0f, block: Graphics2D.() -> Unit) {
        val t = transform; translate(x.toDouble(), y.toDouble()); scale(k.toDouble(), k.toDouble())
        transform(AffineTransform(1.0, 0.0, lean.toDouble(), 1.0, 0.0, 0.0)); block(); transform = t
    }
    private fun image(w: Int, h: Int, f: File, block: Graphics2D.() -> Unit) {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply { setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); block() }
        ImageIO.write(img, "png", f)
    }

    fun farm(save: Save, now: Long, w: Int, h: Int, top: Float, bottom: Float, f: File) = image(w, h, f) {
        val fit = Fit.of(w.toFloat(), h.toFloat(), top, bottom)
        draw(Art.backdrop(w.toFloat(), h.toFloat(), fit.horizon))
        for (p in FarmScene.build(save, now, 1.3f)) at(fit.x + p.x * fit.scale, fit.y + p.y * fit.scale, fit.scale * p.scale, p.lean) { draw(p.sprite) }
    }

    @JvmStatic fun main(a: Array<String>) {
        val dir = File(a[0]).apply { mkdirs() }
        val now = 10_000_000L
        farm(Save(), now, 1080, 2340, 300f, 520f, File(dir, "start.png"))
        var k = 0
        val busy = Save(plots = List(36) { i ->
            val u = i % 6; val v = i / 6
            if (Field.isHouse(i) || (u + v > 8) || v == 5) Plot() else Plot(true, if (k++ % 9 == 8) null else now - (Balance.GROW_MS * floatArrayOf(.05f, .25f, .5f, .8f, 1f)[(u + v) % 5]).toLong())
        })
        farm(busy, now, 1080, 2340, 300f, 520f, File(dir, "busy.png"))
        farm(busy, now, 2340, 1080, 170f, 190f, File(dir, "wide.png"))
        for (page in 0 until IntroScene.PAGES) image(1080, 1100, File(dir, "intro$page.png")) {
            draw(Art.backdrop(1080f, 1100f, 420f))
            for (p in IntroScene.build(page, 1.3f)) at(540f + p.x * 3, 560f + p.y * 3, 3 * p.scale, p.lean) { draw(p.sprite) }
            at(540f, 60f, 4f) { draw(Art.arrow) }; at(660f, 60f, 4f) { draw(Art.bookIcon) }
        }
        image(1200, 620, File(dir, "people.png")) {
            color = Color(0xFFF1F4); fillRect(0, 0, 1200, 620)
            Person.entries.forEachIndexed { i, p -> at(130f + i * 180, 140f, 1.3f) { draw(People.portrait(p, false)) }; at(130f + i * 180, 430f, 1.3f) { draw(People.portrait(p, true)) } }
            listOf(Art.riceIcon, Art.coinIcon, Art.kotoIcon, Art.rainIcon, Art.soundIcon).forEachIndexed { i, s -> color = Color(0x7FB8E0); fillOval(690 + i * 100, 60, 90, 90); at(735f + i * 100, 105f, 3f) { draw(s) } }
            Art.rice.forEachIndexed { i, s -> at(735f + i * 100, 330f, 1.2f) { draw(Art.paddy); draw(s) } }
            Person.entries.forEachIndexed { i, p -> at(760f + i * 130, 560f, 3f) { draw(People.figure(p)) } }
        }
    }
}
