// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Printed characters. Compare the shapes without requiring a particular stroke order or speed. */
internal object InkRecognizer {
    data class Point(val x: Float, val y: Float)
    private class Shape(val character: Char, val samples: List<Point>)
    private const val SAMPLES = 44

    // Original centre-line sketches on a ten by ten grid. Each space separates strokes.
    private val shapes by lazy {
        buildList {
            fun sketch(character: Char, vararg paths: String) {
                for (path in paths) {
                    val strokes = path.split(' ').map { stroke -> stroke.chunked(2).map {
                        Point(it[0].digitToInt().toFloat(), it[1].digitToInt().toFloat())
                    } }
                    add(Shape(character, sample(strokes)))
                }
            }
            sketch('A', "094089 2676", "09405089 2777")
            sketch('B', "090060817343047487695909")
            sketch('C', "81703011030719396988")
            sketch('D', "090040718385774909")
            sketch('E', "70000979 0464")
            sketch('F', "700009 0464")
            sketch('G', "817030110307193969888554")
            sketch('H', "0009 8089 0484")
            sketch('I', "0060 3039 0969", "5059")
            sketch('J', "1070 606849291807", "6067492908")
            sketch('K', "0009 700579")
            sketch('L', "000969")
            sketch('M', "0900459089", "0900479099", "0900448089")
            sketch('N', "09008980", "09107980")
            sketch('O', "400112061839697887827040")
            sketch('P', "0900507183745505")
            sketch('Q', "400112061839697887827040 5589")
            sketch('R', "0900507183745505 4589")
            sketch('S', "815020010324657688693908")
            sketch('T', "0080 4049")
            sketch('U', "0007193959788080", "0007194959788780")
            sketch('V', "004980")
            sketch('W', "0029446980", "0029426990")
            sketch('X', "0089 8009")
            sketch('Y', "004580 4549", "0045 804549")
            sketch('Z', "00800989", "00700979 1565")
            sketch('0', "300102061839597786827030", "400112061839697887827040 0871")
            sketch('1', "024049", "124049 1979", "5059")
            sketch('2', "02205071640979")
            sketch('3', "0120507273446577895908", "0070346476785909")
            sketch('4', "400666 5059", "600676 6069")
            sketch('5', "700004547678591908")
            sketch('6', "605022041739597776542405")
            sketch('7', "008029", "007029 1555")
            sketch('8', "302001032464767859190726446473715030")
            sketch('9', "5605341311205062644505 606829", "7060200113446461706879")
        }
    }

    fun recognise(strokes: List<List<Point>>): List<Char> {
        if (strokes.size > 12 || strokes.sumOf { it.size } > 4096 ||
            strokes.any { line -> line.any { !it.x.isFinite() || !it.y.isFinite() } }) return emptyList()
        val marks = sample(strokes)
        if (marks.isEmpty()) return emptyList()
        return shapes.map { it.character to (distance(marks, it.samples) + distance(it.samples, marks)) }
            .sortedBy { it.second }.map { it.first }.distinct().take(5)
    }

    private fun distance(a: List<Point>, b: List<Point>): Float {
        var total = 0f
        var farthest = 0f
        for (point in a) {
            var nearest = Float.MAX_VALUE
            for (other in b) {
                val dx = other.x - point.x
                val dy = other.y - point.y
                nearest = min(nearest, dx * dx + dy * dy)
            }
            total += nearest
            farthest = max(farthest, nearest)
        }
        return total / a.size + .12f * farthest
    }

    private fun sample(strokes: List<List<Point>>): List<Point> {
        val segments = strokes.flatMap { it.zipWithNext() }
        if (segments.isEmpty()) return emptyList()
        val points = strokes.flatten()
        val x = points.minOf { it.x }
        val width = points.maxOf { it.x } - x
        val y = points.minOf { it.y }
        val height = points.maxOf { it.y } - y
        val scale = max(width, height)
        if (scale == 0f || !scale.isFinite()) return emptyList()
        val lengths = segments.map { (a, b) -> hypot(b.x - a.x, b.y - a.y) }
        val step = lengths.sum() / SAMPLES
        if (step <= 0f || !step.isFinite()) return emptyList()
        val result = ArrayList<Point>(SAMPLES)
        var remaining = step / 2f
        for ((index, pair) in segments.withIndex()) {
            val (a, b) = pair
            val length = lengths[index]
            if (length == 0f) continue
            while (remaining <= length && result.size < SAMPLES) {
                val t = remaining / length
                result.add(Point((a.x + (b.x - a.x) * t - x - width / 2f) / max(width, .68f * scale),
                    (a.y + (b.y - a.y) * t - y - height / 2f) / scale))
                remaining += step
            }
            remaining -= length
        }
        return result
    }
}
