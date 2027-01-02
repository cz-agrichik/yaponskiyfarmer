package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.Ask
import angr.yaponskiyfarmer.core.art.*
import angr.yaponskiyfarmer.core.school.*
import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.Glyphs
import angr.yaponskiyfarmer.core.write.Shapes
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
    private val letters = Font.createFont(Font.TRUETYPE_FONT, File(System.getProperty("font", "app/src/main/res/font/mplus_rounded_500.ttf")))
    private val kana = Font("Noto Sans CJK JP", Font.PLAIN, 10)
    private fun Graphics2D.width(t: String, size: Float) = getFontMetrics((if (t.any { it in 'ぁ'..'ヿ' || it in '一'..'龯' }) kana else letters).deriveFont(size)).stringWidth(t).toFloat()
    /** Text by its middle and top; a line is LINE sizes high. */
    private fun Graphics2D.chalk(t: String, x: Float, y: Float, size: Float, c: Int) {
        font = (if (t.any { it in 'ぁ'..'ヿ' || it in '一'..'龯' }) kana else letters).deriveFont(size); color = Color(c)
        drawString(t, x - width(t, size) / 2, y + size * (Chalk.LINE / 2 + .37f))
    }
    private fun Graphics2D.classroom(t: Teacher, say: Say, w: Float, h: Float) {
        val c = Classroom(w, h); val b = say.board!!
        draw(c.back); at(c.teacherX, c.teacherY, c.scale) { draw(Teachers.portrait(t, say.mood)) }; draw(c.front)
        val size = Chalk.size(b, c.right - c.left - 16, c.bottom - c.top - 10); val u = Chalk.under(size)
        fun wide(x: BoardWord) = maxOf(width(x.text, size), width(x.kiriji ?: "", u))
        fun wide(x: BoardCell) = maxOf(x.words.map { wide(it) }.sum() + Chalk.gapWord(size) * (x.words.size - 1), width(x.note ?: "", Chalk.note(b)))
        var y = (c.top + c.bottom - Chalk.height(b, size)) / 2
        for (r in b.rows) {
            var x = (c.left + c.right - r.map { wide(it) }.sum() - Chalk.gapCell(size) * (r.size - 1)) / 2
            val ruby = if (r.any { q -> q.words.any { z -> z.ja?.parts?.any { it.second != null } == true } }) Chalk.ruby(size) * Chalk.LINE else 0f
            for (q in r) {
                val ww = wide(q); var wx = x + (ww - q.words.map { wide(it) }.sum() - Chalk.gapWord(size) * (q.words.size - 1)) / 2
                for (z in q.words) {
                    val mid = wx + wide(z) / 2
                    chalk(z.text, mid, y + ruby, size, if (z.mark) 0xFFE07A else 0xF7FBF5); var px = mid - width(z.text, size) / 2
                    for ((p, over) in z.ja?.parts.orEmpty()) { if (over != null) chalk(over, px + width(p, size) / 2, y, Chalk.ruby(size), 0xBFE0CF); px += width(p, size) }
                    chalk(z.kiriji ?: "", mid, y + ruby + size * Chalk.LINE, u, if (z.mark) 0xFFE07A else 0xBFE0CF); wx += wide(z) + Chalk.gapWord(size)
                }
                q.note?.let { chalk(it, x + ww / 2, y + ruby + (size + u) * Chalk.LINE, Chalk.note(b), 0xF9C6D3) }
                x += ww + Chalk.gapCell(size)
            }
            y += Chalk.height(Board(listOf(r)), size) + Chalk.gapRow(b, size)
        }
    }
    private fun image(w: Int, h: Int, f: File, block: Graphics2D.() -> Unit) {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply { setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); block() }
        ImageIO.write(img, "png", f)
    }

    fun farm(save: Save, now: Long, w: Int, h: Int, top: Float, bottom: Float, f: File, seconds: Float = 1.3f, trip: Float? = null, open: Float = 0f, start: Boolean = false, trouble: Trouble? = null) = image(w, h, f) {
        val fit = if (start) Fit.start(save, w.toFloat(), h.toFloat(), top, bottom) else Fit.of(w.toFloat(), h.toFloat(), top, bottom)
        color = Color(Village.GRASS); fillRect(0, 0, w, h)
        val view = View(-fit.x / fit.scale, -fit.y / fit.scale, (w - fit.x) / fit.scale, (h - fit.y) / fit.scale)
        val all = FarmScene.build(save, now, seconds, view, trip, news = open == 0f, open, trouble)
        println("${f.name}: ${all.size} картинок, ${all.sumOf { it.sprite.ops.size }} контуров")
        for (p in all) at(fit.x + p.x * fit.scale, fit.y + p.y * fit.scale, fit.scale * p.scale, p.lean) { composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, p.alpha.coerceIn(0f, 1f)); draw(p.sprite); composite = AlphaComposite.SrcOver }
    }

    /** The cover of the page in Google Play, 1024 × 500: the village, and the name on the side where it is calm. */
    fun cover(save: Save, now: Long, f: File, title: List<String>, about: List<String>) = image(1024, 500, f) {
        val k = 1.5f; val ox = 772f; val oy = 112f
        color = Color(Village.GRASS); fillRect(0, 0, 1024, 500)
        for (p in FarmScene.build(save, now, 1.3f, View(-ox / k, -oy / k, (1024 - ox) / k, (500 - oy) / k), null, news = false, open = 0f, trouble = null)) at(ox + p.x * k, oy + p.y * k, k * p.scale, p.lean) { draw(p.sprite) }
        color = Color(0x55FFFFFF, true); fill(java.awt.geom.Ellipse2D.Float(-548f, -290f, 990f, 1080f)); color = Color(0xFFFAF0); fill(java.awt.geom.Ellipse2D.Float(-560f, -290f, 990f, 1080f))
        val bold = Font.createFont(Font.TRUETYPE_FONT, File(System.getProperty("font").replace("_500", "_800")))
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        var y = 196f
        font = bold.deriveFont(72f); color = Color(0xE0557A); for (l in title) { drawString(l, 56f, y); y += 80f }
        font = letters.deriveFont(30f); color = Color(0x4A3B52); y -= 18f; for (l in about) { drawString(l, 58f, y); y += 40f }
    }

    @JvmStatic fun main(a: Array<String>) {
        val dir = File(a[0]).apply { mkdirs() }
        val now = 10_000_000L
        farm(Farm.grow(Save(), now - 60_000), now, 1080, 2340, 259f, 951f, File(dir, "start.png"), start = true)   // as the app begins, with grandma's card below
        farm(Farm.grow(Save(), now - 170_000), now, 1080, 1920, 240f, 910f, File(dir, "start_short.png"), start = true)
        var k = 0
        val busy = Save(plots = List(36) { i ->
            val u = i % 6; val v = i / 6
            val c = Crop.entries[(v * 3 + u / 2) % Crop.entries.size]
            if (Field.isHouse(i) || (u + v > 8) || v == 5) Plot(open = u in 1..2) else if (u + v == 8) Plot(open = true) else Plot(true, if (k++ % 9 == 8) null else now - (c.growMs * floatArrayOf(.05f, .25f, .5f, .8f, 1f)[u % 5]).toLong(), c)
        })
        farm(busy, now, 1080, 2340, 259f, 715f, File(dir, "busy.png"), start = true)   // as the app does it at 2.75 pixels in a dp
        farm(busy, now, 2340, 1080, 170f, 190f, File(dir, "wide.png"))
        // the neighbours' gifts, the fine sort, and each of the troubles
        val rich = busy.copy(deliveries = 9, missions = 6, stock = mapOf(Crop.DAIKON to 9), hearts = Neighbour.entries.associateWith { 300 }, asks = mapOf(Neighbour.TANAKA to Ask(mapOf(Crop.DAIKON to 9), 9, 9), Neighbour.KENTA to Ask(mapOf(Crop.TEA to 12), 9, 9), Neighbour.NATSU to Ask(mapOf(Crop.STRAWBERRY to 12), 9, 9)), orders = listOf(Order(Customer.INN, mapOf(Crop.DAIKON to 9), 40)), plots = busy.plots.mapIndexed { i, p -> if (p.bed != null && i % 3 == 0) p.copy(bed = Balance.FINE_CROPS.toList()[i / 3 % 3], fine = true) else p })
        for (t in TroubleKind.entries) farm(rich, now, 1080, 1500, 200f, 120f, File(dir, "trouble_${t.name.lowercase()}.png"), start = true, trouble = Troubles.start(rich, t, now - 6_000, kotlin.random.Random(3)).let { x -> if (t == TroubleKind.CROWS) x.copy(marks = x.marks.mapIndexed { i, m -> if (i == 0) m.copy(caughtAt = now - 300) else m }) else x })
        farm(rich, now, 1500, 1500, 200f, 120f, File(dir, "village.png"))
        cover(rich, now, File(dir, "cover.png"), listOf("Японский", "фермер"), listOf("Ферма, на которой", "учат японский"))
        // the house: closed, on the way, open; at the very beginning and in the middle of the game
        for ((i, x) in listOf(Save() to 1f, busy to 0f, busy to .5f, busy to 1f).withIndex()) farm(x.first, now, 1500, 1500, 330f, 330f, File(dir, "home$i.png"), open = x.second)
        image(1100, 1000, File(dir, "rooms.png")) { color = Color(Village.GRASS); fillRect(0, 0, 1100, 1000); at(550f, 330f, 6f) { draw(Home.rooms()) } }
        // what the family gets for petals
        image(1500, 1560, File(dir, "treats.png")) {
            color = Color(0xFFF6F2); fillRect(0, 0, 1500, 1560)
            val font0 = Font.createFont(Font.TRUETYPE_FONT, File(System.getProperty("font")))
            for ((r, t) in Treat.entries.withIndex()) for ((i, x) in Treats.page(t).styles.withIndex()) {
                val c = 130f + (if (r % 2 == 0) 0 else 750) + i * 240; val y = r / 2 * 780f + 40
                val p = Person.entries.firstOrNull { it.treat == t }
                if (p == null) { at(c, y + 180, 1.35f) { draw(Home.sample(x.id)) }; at(c, y + 330, 1.35f) { draw(Home.rooms(x.id)) } }
                else { at(c, y + 190, 1.5f) { draw(People.dressed(p, x.id)) }; at(c, y + 560, 1.9f) { draw(People.figure(p, x.id)) } }
                color = Color(0x4A3B52); font = font0.deriveFont(24f); drawString(x.name, c - fontMetrics.stringWidth(x.name) / 2, y + 640)
                if (i == 1) { font = font0.deriveFont(30f); val h = "${Treats.page(t).title}, ${t.koto}"; drawString(h, c - fontMetrics.stringWidth(h) / 2, y + 12) }
            }
        }
        farm(rich.copy(treats = mapOf(Treat.TATAMI to "ryukyu", Treat.UNIFORM to "sailor", Treat.WORKWEAR to "overall", Treat.KIMONO to "yukata")), now, 1500, 1500, 330f, 330f, File(dir, "home4.png"), open = 1f)
        image(1900, 1300, File(dir, "mats.png")) {
            color = Color(Village.GRASS); fillRect(0, 0, 1900, 1300)
            for ((i, x) in (listOf(null) + Treats.page(Treat.TATAMI).styles.map { it.id }).withIndex()) at(470f + i % 2 * 940, 220f + i / 2 * 620, 5f) { draw(Home.rooms(x)) }
            for ((i, x) in Treats.page(Treat.TATAMI).styles.withIndex()) at(1000f + i * 5, 90f + i * 560, 1.2f) { draw(Home.sample(x.id)) }
        }
        // the lessons' blackboards, as LessonScreen puts them together
        for ((k, id) in listOf("syllables", "hiragana", "combos", "scripts", "desu", "not", "kore", "verb", "where", "adjectives", "home", "katakana", "clock", "which", "te-sound", "was", "sides", "because", "may", "want").withIndex()) image(720, 700, File(dir, "class${k.toString().padStart(2, '0')}.png")) {
            val l = Lessons.byId.getValue(id); val x = l.scenes.flatMap { it.says }.filter { it.board != null }.maxBy { it.board!!.rows.size * 10 + it.board!!.rows.maxOf { r -> r.size } }
            scale(2.0, 2.0); classroom(l.teacher, x, 360f, 350f)
        }
        image(1300, 1000, File(dir, "teachers.png")) {
            color = Color(0xFFF1D6); fillRect(0, 0, 1300, 1000)
            Teacher.entries.forEachIndexed { r, t -> Mood.entries.forEachIndexed { i, m -> at(190f + i * 420, 290f + r * 480, 2f) { draw(Teachers.portrait(t, m)) } } }
        }
        // all the kanji by their strokes, with the brush the app writes them with (WritePad.kt); the first stroke is pink
        image(1820, 1120, File(dir, "kanji.png")) {
            color = Color(0xFFFDF8); fillRect(0, 0, 1820, 1120)
            Glyphs.all.forEachIndexed { i, g ->
                val x = 10 + i % 13 * 139; val y = 10 + i / 13 * 139; val s = Shapes.of(g.sign)!!.strokes
                stroke = BasicStroke(128 * (.082f - .0032f * s.size).coerceIn(.036f, .07f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                s.forEachIndexed { n, l -> color = if (n == 0) Color(0xF2668B) else Color(0x4A3B52); val p = java.awt.geom.Path2D.Float(); l.forEachIndexed { k, q -> if (k == 0) p.moveTo(x + q.x * 128, y + q.y * 128) else p.lineTo(x + q.x * 128, y + q.y * 128) }; draw(p) }
            }
        }
        // the library: a small phone, a usual one, one lying on its side
        image(1800, 1500, File(dir, "library.png")) {
            color = Color(0xFFF8EC); fillRect(0, 0, 1800, 1500)
            Mood.entries.forEachIndexed { i, m -> at(220f + i * 400, 180f, 2f) { draw(Cat.portrait(m)) } }
            at(1500f, 240f, 5f) { draw(Cat.figure) }; at(1700f, 100f, 6f) { draw(Art.gearIcon) }
            fun room(w: Float, x: Float, y: Float, m: Mood) { val r = LibraryRoom(w, 176f); at(x, y, 2.1f) { draw(r.back) }; at(x + r.catX * 2.1f, y + r.catY * 2.1f, 2.1f * r.scale) { draw(Cat.portrait(m)) }; at(x, y, 2.1f) { draw(r.front) } }
            room(288f, 40f, 480f, Mood.CALM); room(328f, 900f, 480f, Mood.WONDER); room(560f, 40f, 950f, Mood.HAPPY)
        }
        for (i in 0..5) farm(busy, now, 1080, 1500, 200f, 120f, File(dir, "road$i.png"), seconds = 3f + i * 7f, trip = if (i == 0) .8f else if (i == 1) 2.6f else if (i == 2) FarmScene.TRIP - 1f else null)
        for (page in 0 until IntroScene.PAGES) image(1080, 1100, File(dir, "intro$page.png")) {
            draw(Art.backdrop(1080f, 1100f, 420f))
            for (p in IntroScene.build(page, 1.3f)) at(540f + p.x * 3, 560f + p.y * 3, 3 * p.scale, p.lean) { draw(p.sprite) }
            at(540f, 60f, 4f) { draw(Art.arrow) }; at(660f, 60f, 4f) { draw(Art.schoolIcon) }
        }
        image(1200, 1420, File(dir, "crops.png")) {
            color = Color(0xB9DD8C); fillRect(0, 0, 1200, 1420)
            Balance.FINE_CROPS.forEachIndexed { r, c -> at(60f, 1045f + r * 135, 3.4f) { draw(Art.icon(c)) }; Art.finePlants.getValue(c).forEachIndexed { i, s -> at(220f + i * 200, 1045f + r * 135, 2.6f) { draw(Art.fineBed.getValue(c)); draw(s); at(-14f, -16f, .8f) { draw(Art.star) }; at(12f, -24f, .5f) { draw(Art.star) } } } }
            Crop.entries.forEachIndexed { r, c -> at(60f, 100f + r * 135, 3.4f) { draw(Art.icon(c)) }; Art.plants.getValue(c).forEachIndexed { i, s -> at(220f + i * 200, 100f + r * 135, 2.6f) { draw(Art.bed.getValue(c)); draw(s) } } }
        }
        image(1600, 1000, File(dir, "people.png")) {
            color = Color(0xFFF1F4); fillRect(0, 0, 1600, 1000)
            Person.entries.forEachIndexed { i, p -> at(130f + i * 220, 170f, 1.6f) { draw(People.portrait(p, false)) }; at(130f + i * 220, 510f, 1.6f) { draw(People.portrait(p, true)) } }
            (listOf(Art.scarecrow, Art.postbox, Art.banner, Art.tanuki, Art.crow, Art.crowUp, Art.bicycle, Art.shrine) + Art.washing).forEachIndexed { i, s -> at(70f + i * 122, 860f, 2.4f) { draw(s) } }
            listOf(Art.heartIcon, Art.heartEmpty, Art.star).forEachIndexed { i, s -> at(70f + i * 60, 950f, 2f) { draw(s) } }
        }
    }
}
