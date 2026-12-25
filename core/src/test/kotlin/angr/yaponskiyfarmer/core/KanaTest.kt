package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.write.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class KanaTest {
    private val taken = angr.yaponskiyfarmer.core.school.Lessons.byId.keys

    @Test fun signs() {
        assertEquals(104 * 2, Kana.all.size)
        assertEquals(Kana.all.size, Kana.byText.size)
        for (a in Alphabet.entries) assertEquals(46, Kana.plain(a).size)
        for (s in Kana.all) {
            if (s.kind == KanaKind.PLAIN) assertNotNull("${s.text}: no hint", s.hint)
            assertEquals(s.text, s.kind != KanaKind.SMALL, s.writable)
        }
        // tasks by sound must have one answer
        for (a in Alphabet.entries) assertEquals(104, Kana.of(a).map { it.ask }.toSet().size)
        assertEquals("いますかし", Kana.next(Alphabet.HIRAGANA, Save(lessons = taken), 5).joinToString("") { it.text })
    }

    /** The signs go by the words they make: every sign once, a voiced one after its plain one, twins apart — and new words to read all the time. */
    @Test fun order() {
        val base = "がぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽ" zip "かきくけこさしすせそたちつてとはひふへほはひふへほ"
        for (a in Alphabet.entries) {
            val l = Kana.order.getValue(a); assertEquals(Kana.of(a).toSet(), l.toSet()); assertEquals(104, l.size)
            fun at(c: Char) = l.indexOfFirst { it.text == "${if (a == Alphabet.HIRAGANA) c else c + 0x60}" }
            for ((v, p) in base) assertTrue("$v before $p", at(v) > at(p))
            for ((i, x) in l.withIndex()) if (x.kind != KanaKind.SMALL) for (y in l.subList(maxOf(0, i - 2), i)) assertFalse("${x.text} next to ${y.text}", y.text in Kana.alike(x) && !(x.kind == KanaKind.VOICED && y.kind == KanaKind.PLAIN && (x.text[0] - y.text[0]) in 1..2))
        }
        fun words(l: List<Sign>) = Save(signs = l.associate { it.text to WordState() }).let { s -> Words.n5.count { it.kana.length > 1 && Kana.readable(it.kana, s) } }
        val l = Kana.order.getValue(Alphabet.HIRAGANA); val rows = Kana.of(Alphabet.HIRAGANA)
        println("Слов можно прочитать: " + listOf(5, 10, 15, 20, 25, 30, 40, 50, 60, 71).joinToString { "$it — ${words(l.take(it))} (рядами ${words(rows.take(it))})" })
        assertTrue(words(l.take(5)) >= 5); assertTrue(words(l.take(25)) > 150); for (n in listOf(15, 20, 25, 30, 40, 50)) assertTrue("$n", words(l.take(n)) > words(rows.take(n)))
        println("Знакомство: " + l.take(71).mapIndexed { i, x -> "${x.text} ${Kana.example(x, Save(signs = l.take(i).associate { it.text to WordState() }))?.kana}" })
        println("Знакомство: " + Kana.order.getValue(Alphabet.KATAKANA).let { k -> k.take(71).mapIndexed { i, x -> "${x.text} ${Kana.example(x, Save(signs = (l + k.take(i)).associate { it.text to WordState() }))?.kana}" } })
    }

    @Test fun readable() {
        val s = Save(signs = "ねこみずかつやきょがう".associate { "$it" to WordState() })
        assertTrue(Kana.readable("ねこ", s)); assertFalse(Kana.readable("いぬ", s)); assertTrue("っ — with つ", Kana.readable("がっこう", s))
        assertFalse("きゃ is a sign of its own", Kana.readable("きゃ", s)); assertTrue(Kana.readable("きゃ", s.copy(signs = s.signs + ("きゃ" to WordState())))); assertFalse(Kana.readable("コーヒー", s))
    }

    // ---------------------------------------------------------------- the handwriting

    private fun Random.gauss() = sqrt(-2f * ln(nextFloat().coerceAtLeast(1e-6f))) * cos(2 * PI.toFloat() * nextFloat())

    /** A made-up hand: tilt, stretch, bends, strokes a little out of place, another size ([z]). [m]: 1 — ordinary, 2 — awful. */
    private fun hand(s: List<Stroke>, r: Random, m: Float, z: Float): List<Stroke> {
        val a = r.gauss() * .07f * m; val kx = 1 + r.gauss() * .09f * m; val ky = 1 + r.gauss() * .09f * m
        val w = List(4) { floatArrayOf(r.gauss() * .022f * m, r.nextFloat() * 5 + 1.5f, r.nextFloat() * 6.3f, r.gauss() * .022f * m, r.nextFloat() * 5 + 1.5f, r.nextFloat() * 6.3f) }
        return s.map { st ->
            val dx = r.gauss() * .028f * m; val dy = r.gauss() * .028f * m
            st.map { p ->
                var x = p.x + dx - .5f; var y = p.y + dy - .5f
                for (f in w) { x += f[0] * sin(f[1] * y + f[2]); y += f[3] * sin(f[4] * x + f[5]) }
                x *= kx; y *= ky
                Pt((x * cos(a) - y * sin(a)) * z + .5f, (x * sin(a) + y * cos(a)) * z + .5f)
            }
        }
    }

    /** The sign's strokes by such a hand: the size and the place are near the model's — each next stroke is drawn to the ones already put right. */
    private fun near(s: List<Stroke>, r: Random, m: Float) = hand(s, r, m, .82f + r.nextFloat() * .3f)

    @Test fun ownHandIsAccepted() {
        val r = Random(7); var ok = 0; var n = 0; var clean = 0; var signs = 0
        val bad = HashMap<String, Int>()
        for (s in Shapes.all.values) repeat(20) {
            val h = near(s.strokes, r, 1f); var fine = true
            h.forEachIndexed { i, x -> n++; val w = Judge.stroke(x, s.sign, i); if (w == null) ok++ else { fine = false; bad.merge("${s.sign}$i $w", 1, Int::plus) } }
            signs++; if (fine) clean++
        }
        println("Своя рука: черт принято ${ok * 1000 / n / 10f}%, знаков с первого раза ${clean * 1000 / signs / 10f}%; чаще всего мимо: ${bad.entries.sortedByDescending { it.value }.take(6)}")
        assertTrue("$ok of $n", ok >= n * .985)
        // a careless hand — half as sloppy again, on the plain kana; the player asked not to be strict with it
        val hurried = Random(6); var taken = 0; var drawn = 0
        for (x in Shapes.all.values) if (x.sign < '一') repeat(12) { near(x.strokes, hurried, 1.7f).forEachIndexed { i, h -> drawn++; if (Judge.stroke(h, x.sign, i) == null) taken++ } }
        println("Небрежная рука: черт принято ${taken * 1000 / drawn / 10f}%")
        for (s in Shapes.all.values) s.strokes.forEachIndexed { i, x -> assertNull("${s.sign} $i", Judge.stroke(x, s.sign, i)) }
    }

    @Test fun anotherStrokeIsNot() {
        val r = Random(8)
        // from the wrong end; another stroke of the same sign (those that differ to the eye); a stroke of any other sign; a scribble
        var back = 0; var backs = 0; var order = 0; var orders = 0; var any = 0; var anys = 0; var mess = 0
        val soft = HashMap<String, Int>()
        for (s in Shapes.all.values) repeat(6) {
            val h = near(s.strokes, r, 1f)
            for (i in h.indices) {
                if (!(s.sign in "ヒビピ" && i == 0)) { backs++; if (Judge.stroke(h[i].reversed(), s.sign, i) == null) back++ }
                for (j in h.indices) if (j != i && Judge.far(Line(s.strokes[j]), Line(s.strokes[i])) > .2f) { orders++; if (Judge.stroke(h[j], s.sign, i) == null) { order++; soft.merge("${s.sign} $j вместо $i", 1, Int::plus) } }
            }
            val o = Shapes.all.values.random(r); val j = o.strokes.indices.random(r); val i = h.indices.random(r)
            if (Judge.far(Line(o.strokes[j]), Line(s.strokes[i])) > .2f) { anys++; if (Judge.stroke(near(o.strokes, r, 1f)[j], s.sign, i) == null) any++ }
            if (Judge.stroke(List(12) { Pt(r.nextFloat(), r.nextFloat()) }, s.sign, i) == null) mess++
        }
        var early = 0; var seen = 0; val kind = HashMap<Remark?, Int>()
        for (s in Shapes.all.values) repeat(4) {
            val h = near(s.strokes, r, 1f)
            for (i in h.indices) for (j in i + 1 until h.size) if (Judge.far(Line(s.strokes[j]), Line(s.strokes[i])) > .2f) { seen++; if (Judge.stroke(h[j], s.sign, i) == Remark.ORDER) early++ }
            val o = Shapes.all.values.random(r); val x = near(o.strokes, r, 1f).random(r); kind.merge(Judge.stroke(x, s.sign, h.indices.random(r)), 1, Int::plus)
        }
        println("Черта из этого же знака, но раньше времени: узнана в ${early * 1000L / seen / 10f}% случаев; чужая черта — $kind")
        assertTrue(early > seen * .95)
        println("Не та черта прошла: задом наперёд $back из $backs, не по порядку $order из $orders, чужая $any из $anys, каракули $mess")
        assertTrue(back <= backs * .02); assertTrue(order <= orders * .03); assertTrue(any <= anys * .05); assertEquals(0, mess)
    }

    @Test fun remarks() {
        val a = Shapes.of('あ')!!.strokes
        assertEquals(Remark.ORDER, Judge.stroke(a[1], 'あ', 0)); assertEquals(Remark.BACKWARDS, Judge.stroke(a[0].reversed(), 'あ', 0))
        val ki = Shapes.of('き')!!.strokes
        assertEquals("the lower bar first", Remark.ORDER, Judge.stroke(ki[1], 'き', 0))
        assertEquals("as in print", Remark.JOINED, Judge.stroke(ki[2] + ki[3], 'き', 2))
        assertEquals(Remark.SHORT, Judge.stroke(Line.begin(a[2], .5f), 'あ', 2))
        assertEquals(Remark.WRONG, Judge.stroke(listOf(Pt(.1f, .9f), Pt(.9f, .9f), Pt(.9f, .1f)), 'あ', 0))
        // only the way of the stroke tells these apart
        assertNotNull("ツ for シ", Judge.stroke(Shapes.of('ツ')!!.strokes[2], 'シ', 2)); assertNotNull("ソ for ン", Judge.stroke(Shapes.of('ソ')!!.strokes[1], 'ン', 1))
        assertNotNull(Judge.stroke(Shapes.of('シ')!!.strokes[2], 'ツ', 2)); assertNotNull(Judge.stroke(Shapes.of('ン')!!.strokes[1], 'ソ', 1))
        assertNotNull("ろ for る", Judge.stroke(Shapes.of('ろ')!!.strokes[0], 'る', 0)); assertNotNull("ぬ for め", Judge.stroke(Shapes.of('ぬ')!!.strokes[1], 'め', 1))
    }

    /** From memory: a slip takes a life and gives the line; over the grey sign nothing is counted. */
    @Test fun writingStrokeByStroke() {
        val a = Shapes.of('あ')!!.strokes
        var w = Writing.test('あ'); assertEquals(3, w.left)
        for (s in a) w = w.draw(s)
        assertTrue(w.over && w.done && !w.failed); assertEquals(0, w.slips); assertSame("the sign is done", w, w.draw(a[0]))
        val bad = listOf(Pt(.1f, .9f), Pt(.9f, .9f), Pt(.9f, .1f)); assertEquals(Remark.WRONG, Judge.stroke(bad, 'あ', 0))
        w = Writing.test('あ').draw(bad); assertEquals(2, w.left); assertTrue("the line is given", w.show); assertNotNull(w.remark)
        w = w.draw(a[0]); assertEquals(1, w.passed); assertNull("the remark goes with the right stroke", w.remark); assertFalse("the next one — from memory again", w.show)
        w = w.draw(a[1]).draw(a[2]); assertTrue(w.done); assertEquals(1, w.slips)
        val touched = Writing.test('あ'); assertSame("a touch is not a stroke", touched, touched.draw(listOf(Pt(.5f, .5f))))
        w = Writing.test('あ').draw(bad).draw(bad).draw(bad); assertTrue("no lives left", w.failed && w.over && !w.done); assertSame(w, w.draw(a[0]))
        w = Writing.test('あ').hint(); assertTrue("a life for the line", w.show); assertEquals(2, w.left); assertSame("it lies there already", w, w.hint())
        val si = Shapes.of('し')!!.strokes
        w = Writing.test('し').draw(si[0].reversed()).draw(si[0].reversed()); assertEquals(1, w.left); assertFalse("it would be the whole sign", w.show); assertTrue(w.draw(si[0]).done); assertTrue(Writing.test('し').hint().failed)
        w = Writing('あ'); repeat(Writing.PATIENCE + 1) { w = w.draw(a[2]) }
        assertEquals("nobody gets stuck over the model", 1, w.passed); assertFalse(w.failed)
        // a right stroke that comes too early costs nothing, however many times
        w = Writing.test('あ'); repeat(4) { w = w.draw(a[2]); assertEquals(Remark.ORDER, w.remark); assertTrue(w.free) }
        assertEquals("as if it hadn't been drawn", 3, w.left); assertFalse(w.show); assertEquals(0, w.passed)
        for (x in a) w = w.draw(x); assertTrue(w.done && !w.free); assertEquals("and the sign is learnt at once", 0, w.slips)
        // from the wrong end, in another place: the first time — only a word about it, the second — a life
        w = Writing.test('あ').draw(a[0].reversed()); assertEquals(Remark.BACKWARDS, w.remark); assertEquals(3, w.left); assertTrue(w.free); assertFalse(w.show)
        assertEquals("told once", 2, w.draw(a[0].reversed()).left); w = w.draw(a[0]); assertEquals(1, w.passed); assertFalse("the next stroke — from the beginning", w.warned)
        val low = a[0].map { Pt(it.x, it.y + .45f) }; w = Writing.test('あ').draw(low); assertEquals(Remark.ASIDE, w.remark); assertEquals(3, w.left); assertEquals(2, w.draw(low).left)
        for (n in 1..14) assertTrue(angr.yaponskiyfarmer.core.game.Balance.lives(n) in 2..5)
    }
}
