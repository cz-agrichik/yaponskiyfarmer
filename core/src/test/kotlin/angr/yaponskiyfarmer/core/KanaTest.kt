package angr.yaponskiyfarmer.core

import angr.yaponskiyfarmer.core.game.*
import angr.yaponskiyfarmer.core.learn.*
import angr.yaponskiyfarmer.core.write.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class KanaTest {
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
        assertEquals("あいうえお", Kana.nextRow(Alphabet.HIRAGANA, Save()).joinToString("") { it.text })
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
        val r = KanaRound(Alphabet.HIRAGANA, Save(), 0, Random(1))
        assertTrue(r.card is SignCard.Meet)
        assertEquals("each of five is read and written", 10, play(r, 0) { true })
        assertEquals(10, r.earned); assertEquals(5, r.progress.size)
        val x = KanaRound(Alphabet.HIRAGANA, Save(), 0, Random(2))
        var first = true
        assertEquals("one mistake — one more question, nothing lost", 11, play(x, 0) { !first.also { first = false } })
        assertEquals(10, x.earned)
    }

    /** Both alphabets can be gone through, a few rounds a day. */
    @Test fun wholeCourse() {
        val rnd = Random(4)
        var s = Save()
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

    /** A made-up hand: tilt, stretch, bends, strokes a little out of place, another size and place. [m]: 1 — ordinary, 2 — awful. */
    private fun hand(s: List<Stroke>, r: Random, m: Float): List<Stroke> {
        val a = r.gauss() * .07f * m; val kx = 1 + r.gauss() * .09f * m; val ky = 1 + r.gauss() * .09f * m; val z = .5f + r.nextFloat() * .6f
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

    @Test fun ownHandIsAccepted() {
        val r = Random(7); var ok = 0; var n = 0
        for (s in Shapes.all.values) repeat(6) { n++; if (Judge.look(hand(s.strokes, r, 1f), s.sign).right) ok++ }
        assertTrue("$ok of $n", ok >= n * .98)
        for (s in Shapes.all.values) Judge.look(s.strokes, s.sign).let { assertEquals("${s.sign}", Grade.FINE, it.grade); assertEquals(100, it.percent) }
    }

    @Test fun anotherSignIsNot() {
        val r = Random(8); var ok = 0; var n = 0
        for (s in Shapes.all.values) for (t in Shapes.alphabet(s.sign).shuffled(r).take(12)) if (t !== s) { n++; if (Judge.look(hand(t.strokes, r, 1f), s.sign).right) ok++ }
        assertTrue("$ok of $n taken for right", ok <= n * .01)
        // the pairs everybody mixes up
        for ((drawn, asked) in listOf('シ' to 'ツ', 'ツ' to 'シ', 'ソ' to 'ン', 'ン' to 'ソ', 'ぬ' to 'め', 'め' to 'ぬ', 'る' to 'ろ', 'さ' to 'ち', 'は' to 'ほ', 'か' to 'が', 'わ' to 'ね', 'れ' to 'ね', 'ク' to 'タ')) {
            val v = Judge.look(Shapes.of(drawn)!!.strokes, asked)
            assertFalse("$drawn for $asked", v.right)
            if (Shapes.of(drawn)!!.strokes.size == Shapes.of(asked)!!.strokes.size) assertEquals("$drawn for $asked", listOf(Remark.LooksLike(drawn)), v.remarks)
        }
    }

    @Test fun remarks() {
        val a = Shapes.of('あ')!!.strokes
        assertEquals(listOf(Remark.Order), Judge.look(listOf(a[1], a[0], a[2]), 'あ').remarks)
        assertEquals(listOf(Remark.Backwards(0)), Judge.look(listOf(a[0].reversed(), a[1], a[2]), 'あ').remarks)
        assertTrue("an order is not a mistake", Judge.look(listOf(a[1], a[0], a[2]), 'あ').right)
        assertEquals(Remark.Missing(1), Judge.look(listOf(a[0], a[2]), 'あ').remarks.first())
        assertFalse(Judge.look(emptyList(), 'あ').right)
        assertFalse(Judge.look(listOf(listOf(Pt(.5f, .5f))), 'あ').right)
        val ki = Shapes.of('き')!!.strokes
        val joined = Judge.look(listOf(ki[0], ki[1], ki[2] + ki[3]), 'き')
        assertTrue("き in three strokes, as in print", joined.right); assertEquals(listOf(Remark.Count(4, 3)), joined.remarks)
        // over the model: the right stroke, the next one instead, the right one from its end
        assertNull(Judge.traced(a[0], 'あ', 0)); assertTrue(Judge.traced(a[1], 'あ', 0) is Remark.Crooked); assertEquals(Remark.Backwards(0), Judge.traced(a[0].reversed(), 'あ', 0))
        for (s in Shapes.all.values) s.strokes.forEachIndexed { i, x -> assertNull("${s.sign} $i", Judge.traced(x, s.sign, i)) }
    }
}
