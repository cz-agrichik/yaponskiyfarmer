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
        assertEquals("あいうえお", Kana.nextRow(Alphabet.HIRAGANA, Save(lessons = taken)).joinToString("") { it.text })
    }

    @Test fun readable() {
        val s = Save(signs = "ねこみずかつやきょがう".associate { "$it" to WordState() })
        assertTrue(Kana.readable("ねこ", s)); assertFalse(Kana.readable("いぬ", s)); assertTrue("っ — with つ", Kana.readable("がっこう", s))
        assertTrue(Kana.readable("きゃ", s)); assertFalse(Kana.readable("コーヒー", s))
    }

    private fun play(r: KanaRound, now: Long, right: () -> Boolean): Int {
        var n = 0; var guard = 0
        while (r.card != null) {
            val c = r.card!!
            if (c is SignCard.Choice) { assertEquals(4, c.options.map { it.sound }.toSet().size); assertTrue(c.sign in c.options) }
            if (r.needsAnswer) { r.answer(right(), now); n++ }
            r.next(); assertTrue(guard++ < 300)
        }
        return n
    }

    @Test fun firstRow() {
        val r = KanaRound(Alphabet.HIRAGANA, Save(lessons = taken), 0, Random(1))
        assertTrue(r.card is SignCard.Meet)
        assertEquals("each of five is read and written", 10, play(r, 0) { true })
        assertEquals(10, r.earned); assertEquals(5, r.progress.size)
        val x = KanaRound(Alphabet.HIRAGANA, Save(lessons = taken), 0, Random(2))
        var first = true
        assertEquals("one mistake — one more question, nothing lost", 11, play(x, 0) { !first.also { first = false } })
        assertEquals(10, x.earned)
    }

    /** Both alphabets can be gone through, a few rounds a day. */
    @Test fun wholeCourse() {
        val rnd = Random(4)
        var s = Save(lessons = taken)
        var days = 0
        while (Kana.all.any { it.text !in s.signs }) {
            for (k in 0 until 4) for (a in Alphabet.entries) {
                val now = days * 86_400_000L + k * 20 * 60_000L
                val r = KanaRound(a, s, now, rnd)
                play(r, now) { rnd.nextInt(10) > 0 }
                s = s.copy(signs = r.progress)
            }
            assertTrue("never ends", days++ < 60)
        }
        println("Обе азбуки со всеми сочетаниями — за $days дней по 4 подхода")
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
        println("Не та черта прошла: задом наперёд $back из $backs, не по порядку $order из $orders, чужая $any из $anys, каракули $mess; $soft")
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

    @Test fun writingStrokeByStroke() {
        val a = Shapes.of('あ')!!.strokes
        var w = Writing('あ')
        for (s in a) w = w.draw(s)
        assertTrue(w.over); assertEquals(Grade.FINE, w.grade); assertSame("the sign is done", w, w.draw(a[0]))
        w = Writing('あ').draw(a[2]).draw(a[0])
        assertEquals(1, w.passed); assertNull("the remark goes with the right stroke", w.remark); w = w.draw(a[1]).draw(a[2]); assertEquals(Grade.FAIR, w.grade)
        assertSame("a touch is not a stroke", w, w.draw(listOf(Pt(.5f, .5f))))
        w = Writing('あ'); repeat(Writing.TRIES) { assertFalse(w.show); w = w.draw(a[2]) }
        assertTrue("now it is shown", w.show); assertEquals(Grade.WRONG, w.grade); assertEquals(0, w.passed)
        w = w.draw(a[0]); assertFalse(w.show); assertEquals(1, w.passed); assertEquals("a shown stroke is not remembered", Grade.WRONG, w.draw(a[1]).draw(a[2]).grade)
        w = Writing('あ'); repeat(Writing.TRIES * 2 + 1) { w = w.draw(a[2]) }
        assertEquals("nobody gets stuck", 1, w.passed)
    }
}
