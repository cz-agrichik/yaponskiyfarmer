package angr.yaponskiyfarmer.core.write

import angr.yaponskiyfarmer.core.Data
import angr.yaponskiyfarmer.core.art.Seg
import angr.yaponskiyfarmer.core.art.SpriteBuilder

/** A point of a stroke; the sign's square is 0…1 × 0…1, y goes down. */
data class Pt(val x: Float, val y: Float)
typealias Stroke = List<Pt>

/** A sign as it should be written: the strokes in order and direction. [paths] — the same strokes as curves, for drawing (109 × 109). [eitherWay] — those that may be drawn backwards, too. */
class Shape(val sign: Char, val paths: List<List<Seg>>, val eitherWay: Set<Int> = emptySet()) {
    val strokes: List<Stroke> = paths.map { flatten(it) }

    companion object {
        const val BOX = 109f
        private fun flatten(path: List<Seg>): Stroke {
            val out = ArrayList<Pt>()
            var x = 0f; var y = 0f
            for (s in path) when (s) {
                is Seg.Move -> { x = s.x; y = s.y; out += Pt(x / BOX, y / BOX) }
                is Seg.Line -> { x = s.x; y = s.y; out += Pt(x / BOX, y / BOX) }
                is Seg.Cubic -> {
                    for (i in 1..12) {
                        val t = i / 12f; val u = 1 - t
                        out += Pt((u * u * u * x + 3 * u * u * t * s.x1 + 3 * u * t * t * s.x2 + t * t * t * s.x) / BOX, (u * u * u * y + 3 * u * u * t * s.y1 + 3 * u * t * t * s.y2 + t * t * t * s.y) / BOX)
                    }
                    x = s.x; y = s.y
                }
                is Seg.Quad, Seg.Close -> error("KanjiVG has only curves")
            }
            return out
        }
    }
}

/** The strokes of all the kana and of the kanji of N5 (KanjiVG). */
object Shapes {
    val all: Map<Char, Shape> by lazy {
        listOf("kana", "kanji").flatMap { Data.lines("$it/strokes.txt") }
            .associate { l -> val (c, d) = l.split(';', limit = 2); val f = d.split('|'); c[0] to Shape(c[0], f.map { SpriteBuilder.parse(it.removePrefix("~")) }, f.indices.filter { f[it].startsWith("~") }.toSet()) }
    }
    fun of(sign: Char): Shape? = all[sign]
}
